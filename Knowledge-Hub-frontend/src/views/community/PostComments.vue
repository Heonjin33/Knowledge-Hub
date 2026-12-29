<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { DeleteOutlined } from '@ant-design/icons-vue'
import { message } from 'ant-design-vue'
import dayjs from 'dayjs'
import { createCommunityComment, deleteCommunityComment, listCommunityComments } from '@/api'
import type { CommunityCommentVO } from '@/types'
import { ApiError } from '@/utils/request'
import PostForm from './PostForm.vue'

const PAGE_SIZE = 10
const props = defineProps<{ postId: string; commentCount: string }>()
const emit = defineEmits<{
  countChanged: [postId: string, count: string]
  unavailable: [postId: string]
}>()

const comments = ref<CommunityCommentVO[]>([])
const pageNum = ref(1)
const total = ref(0)
const loading = ref(true)
const loadError = ref('')
const draft = ref('')
const submitting = ref(false)
const submitError = ref('')
const deleteTarget = ref<CommunityCommentVO | null>(null)
const deleting = ref(false)
const deleteError = ref('')
let active = true
let requestVersion = 0

function authorName(comment: CommunityCommentVO) {
  return comment.authorNickname?.trim() || '用户'
}

function postUnavailable(error: unknown) {
  if (!(error instanceof ApiError) || error.code !== 40400) return false
  emit('unavailable', props.postId)
  return true
}

async function loadComments(requestedPage = pageNum.value) {
  const version = ++requestVersion
  loading.value = true
  loadError.value = ''
  try {
    const page = await listCommunityComments(props.postId, { pageNum: requestedPage, pageSize: PAGE_SIZE })
    if (version !== requestVersion) return
    const lastPage = Math.max(1, Number(page.pages))
    if (requestedPage > lastPage) {
      await loadComments(lastPage)
      return
    }
    comments.value = page.records
    pageNum.value = requestedPage
    total.value = Number(page.total)
    emit('countChanged', props.postId, page.total)
  } catch (error) {
    if (version !== requestVersion || postUnavailable(error)) return
    loadError.value = error instanceof Error ? error.message : '评论加载失败，请重试'
  } finally {
    if (version === requestVersion) loading.value = false
  }
}

async function publishComment(content: string) {
  if (submitting.value || deleting.value) return
  submitting.value = true
  submitError.value = ''
  try {
    const result = await createCommunityComment(props.postId, content)
    if (!active) return
    draft.value = ''
    emit('countChanged', props.postId, result.commentCount)
    // 新评论排在第一页，重新读取分页可同步其他用户刚发布的评论。
    void loadComments(1)
  } catch (error) {
    if (!active || postUnavailable(error)) return
    submitError.value = error instanceof Error ? error.message : '评论发布失败，请重试'
  } finally {
    submitting.value = false
  }
}

function openDelete(comment: CommunityCommentVO) {
  if (!comment.canDelete || submitting.value || deleting.value) return
  deleteError.value = ''
  deleteTarget.value = comment
}

function closeDelete() {
  if (!deleting.value) deleteTarget.value = null
}

async function confirmDelete() {
  const comment = deleteTarget.value
  if (!comment?.canDelete || deleting.value) return
  deleting.value = true
  deleteError.value = ''
  try {
    const result = await deleteCommunityComment(props.postId, comment.id)
    if (!active) return
    deleteTarget.value = null
    emit('countChanged', props.postId, result.commentCount)
    void loadComments()
  } catch (error) {
    if (!active) return
    if (error instanceof ApiError && error.code === 40400) {
      deleteTarget.value = null
      message.info('评论已删除或不可用')
      void loadComments()
    } else {
      deleteError.value = error instanceof Error ? error.message : '删除评论失败，请重试'
    }
  } finally {
    deleting.value = false
  }
}

onMounted(() => void loadComments())
onBeforeUnmount(() => {
  active = false
  requestVersion++
})
</script>

<template>
  <section id="community-comments" class="comments" aria-labelledby="comments-title">
    <h2 id="comments-title" class="comments-heading">
      评论 <span>{{ commentCount }}</span>
    </h2>

    <PostForm
      v-model="draft"
      :input-id="`comment-${postId}`"
      label="发表评论"
      submit-label="发布评论"
      placeholder="写下你的想法"
      :max-length="500"
      :busy="submitting"
      :error="submitError"
      @submit="publishComment"
      @update:model-value="submitError = ''"
    />

    <div class="comment-feed" :aria-busy="loading">
      <div v-if="loading" role="status" aria-label="正在加载评论">
        <a-skeleton avatar active :paragraph="{ rows: 1 }" />
      </div>
      <div v-else-if="loadError" class="comment-state">
        <p role="alert">{{ loadError }}</p>
        <a-button class="community-button" @click="loadComments()">重试</a-button>
      </div>
      <p v-else-if="comments.length === 0" class="comment-state">暂无评论</p>
      <template v-else>
        <ul class="comment-list">
          <li v-for="comment in comments" :key="comment.id" class="comment">
            <a-avatar :src="comment.authorAvatar || undefined" :size="36" class="comment-avatar" aria-hidden="true">
              {{ Array.from(authorName(comment))[0] }}
            </a-avatar>
            <div class="comment-body">
              <header class="comment-meta">
                <strong>{{ authorName(comment) }}</strong>
                <time :datetime="comment.createTime">{{ dayjs(comment.createTime).format('YYYY-MM-DD HH:mm') }}</time>
              </header>
              <p class="comment-text">{{ comment.content }}</p>
            </div>
            <a-button
              v-if="comment.canDelete"
              type="text"
              class="community-button comment-delete"
              :disabled="submitting"
              :aria-label="`删除 ${authorName(comment)} 的评论`"
              @click="openDelete(comment)"
            >
              <DeleteOutlined aria-hidden="true" />
            </a-button>
          </li>
        </ul>
        <a-pagination
          v-if="total > PAGE_SIZE"
          class="community-pagination"
          :current="pageNum"
          :page-size="PAGE_SIZE"
          :total="total"
          :show-size-changer="false"
          :show-less-items="true"
          responsive
          @change="loadComments"
        />
      </template>
    </div>

    <a-modal
      :open="Boolean(deleteTarget)"
      title="删除这条评论？"
      ok-text="删除评论"
      cancel-text="取消"
      :ok-button-props="{ danger: true, class: 'community-button' }"
      :cancel-button-props="{ disabled: deleting, class: 'community-button' }"
      :confirm-loading="deleting"
      :closable="!deleting"
      :keyboard="!deleting"
      :mask-closable="false"
      @ok="confirmDelete"
      @cancel="closeDelete"
    >
      <p class="comment-text delete-preview">{{ deleteTarget?.content }}</p>
      <p v-if="deleteError" class="delete-error" role="alert">{{ deleteError }}</p>
    </a-modal>
  </section>
</template>

<style scoped>
.comments {
  display: grid;
  min-width: 0;
  gap: 16px;
  padding: clamp(16px, 4vw, 24px);
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
  background: var(--color-bg-white);
  scroll-margin-top: calc(var(--header-height) + 12px);
}

.comments-heading {
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-size: 17px;
}

.comments-heading span,
.comment-meta time {
  color: var(--color-text-light);
  font-size: 13px;
  font-weight: 400;
}

.comment-feed {
  display: grid;
  gap: 12px;
}

.comment-state {
  display: grid;
  justify-items: center;
  gap: 8px;
  padding: 16px 0;
  color: var(--color-text-secondary);
  text-align: center;
  overflow-wrap: anywhere;
}

.comment-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.comment {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding-block: 12px;
  border-top: 1px solid var(--color-border-light);
}

.comment-avatar {
  flex: none;
  background: var(--color-accent-soft);
  color: var(--color-primary);
}

.comment-body {
  flex: 1;
  min-width: 0;
}

.comment-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 2px 8px;
  overflow-wrap: anywhere;
}

.comment-text {
  margin-top: 4px;
  line-height: 1.6;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.comment-delete.ant-btn {
  flex: none;
  width: var(--nav-item-height);
  padding-inline: 0;
  color: var(--color-text-secondary);
}

.delete-preview {
  max-height: 128px;
  overflow-y: auto;
}

.delete-error {
  margin-top: 8px;
  color: var(--color-error);
  overflow-wrap: anywhere;
}
</style>
