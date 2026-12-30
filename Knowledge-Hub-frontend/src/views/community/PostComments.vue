<script setup lang="ts">
import { onBeforeUnmount, ref, watch } from 'vue'
import { DeleteOutlined, LikeFilled, LikeOutlined } from '@ant-design/icons-vue'
import { message } from 'ant-design-vue'
import { createCommunityComment, deleteCommunityComment, listCommunityComments, setCommunityCommentLiked } from '@/api'
import type { CommunityCommentSort, CommunityCommentVO, CommunityPostUpdate } from '@/types'
import { ApiError } from '@/utils/request'
import CommunityTime from './CommunityTime.vue'
import PostForm from './PostForm.vue'

const props = withDefaults(defineProps<{
  postId: string
  commentCount: string
  pageSize?: number
  open?: boolean
}>(), { pageSize: 10, open: true })
const emit = defineEmits<{
  updated: [postId: string, changes: CommunityPostUpdate]
  commentRemoved: [commentId: string]
  unavailable: [postId: string]
}>()

const sorts: { value: CommunityCommentSort; label: string }[] = [
  { value: 'latest', label: '最新' }, { value: 'hot', label: '最热' },
]
const sort = ref<CommunityCommentSort>('latest')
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
const liking = ref(new Set<string>())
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

async function loadComments(requestedPage = pageNum.value, keepRows = false) {
  const version = ++requestVersion
  const requestedSort = sort.value
  pageNum.value = requestedPage
  if (!keepRows) comments.value = []
  loading.value = true
  loadError.value = ''
  try {
    const page = await listCommunityComments(props.postId, {
      pageNum: requestedPage, pageSize: props.pageSize, sort: requestedSort,
    })
    if (version !== requestVersion) return
    const lastPage = Math.max(1, Number(page.pages))
    if (requestedPage > lastPage) {
      await loadComments(lastPage)
      return
    }
    comments.value = page.records
    total.value = Number(page.total)
    emit('updated', props.postId, { commentCount: page.total, topComment: page.topComment })
  } catch (error) {
    if (version !== requestVersion || postUnavailable(error)) return
    loadError.value = error instanceof Error ? error.message : '评论加载失败，请重试'
  } finally {
    if (version === requestVersion) loading.value = false
  }
}

function changeSort(next: CommunityCommentSort) {
  if (next === sort.value) return
  sort.value = next
  void loadComments(1)
}

function changePage(page: number) {
  void loadComments(page)
}

async function publishComment(content: string) {
  if (submitting.value || deleting.value) return
  submitting.value = true
  submitError.value = ''
  try {
    const result = await createCommunityComment(props.postId, content)
    if (!active) return
    draft.value = ''
    emit('updated', props.postId, { commentCount: result.commentCount })
    void loadComments(1)
  } catch (error) {
    if (!active || postUnavailable(error)) return
    submitError.value = error instanceof Error ? error.message : '评论发布失败，请重试'
  } finally {
    submitting.value = false
  }
}

async function toggleLike(comment: CommunityCommentVO) {
  if (liking.value.has(comment.id)) return
  liking.value.add(comment.id)
  try {
    const result = await setCommunityCommentLiked(props.postId, comment.id, !comment.likedByMe)
    if (!active) return
    comments.value = comments.value.map(row => row.id === comment.id ? { ...row, ...result } : row)
    void loadComments(pageNum.value, true)
  } catch (error) {
    if (!active) return
    if (error instanceof ApiError && error.code === 40400) {
      emit('commentRemoved', comment.id)
      message.info('评论已删除或不可用')
      void loadComments(pageNum.value, true)
    } else {
      message.error(error instanceof Error ? error.message : '评论点赞失败，请重试')
    }
  } finally {
    liking.value.delete(comment.id)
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
    comments.value = comments.value.filter(row => row.id !== comment.id)
    emit('commentRemoved', comment.id)
    emit('updated', props.postId, { commentCount: result.commentCount })
    void loadComments(pageNum.value, true)
  } catch (error) {
    if (!active) return
    if (error instanceof ApiError && error.code === 40400) {
      deleteTarget.value = null
      emit('commentRemoved', comment.id)
      message.info('评论已删除或不可用')
      void loadComments()
    } else {
      deleteError.value = error instanceof Error ? error.message : '删除评论失败，请重试'
    }
  } finally {
    deleting.value = false
  }
}

watch(() => props.open, open => {
  if (open) {
    sort.value = 'latest'
    void loadComments(1)
  }
}, { immediate: true })
onBeforeUnmount(() => {
  active = false
  requestVersion++
})
</script>

<template>
  <section :id="`community-comments-${postId}`" class="comments" :aria-labelledby="`comments-title-${postId}`">
    <header class="comments-header">
      <h2 :id="`comments-title-${postId}`" class="comments-heading">{{ commentCount }}条评论</h2>
      <div class="comment-sorts" role="group" aria-label="评论排序">
        <button
          v-for="item in sorts"
          :key="item.value"
          type="button"
          :aria-pressed="sort === item.value"
          @click="changeSort(item.value)"
        >
          {{ item.label }}
        </button>
      </div>
    </header>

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
      <div v-if="loading && comments.length === 0" role="status" aria-label="正在加载评论">
        <a-skeleton avatar active :paragraph="{ rows: 1 }" />
      </div>
      <div v-if="loadError" class="comment-state">
        <p role="alert">{{ loadError }}</p>
        <a-button class="community-button" @click="loadComments()">重试</a-button>
      </div>
      <p v-if="!loading && !loadError && comments.length === 0" class="comment-state">暂无评论</p>
      <template v-if="comments.length">
        <ul class="comment-list">
          <li v-for="comment in comments" :key="comment.id" class="comment">
            <a-avatar :src="comment.authorAvatar || undefined" :size="36" class="comment-avatar" aria-hidden="true">
              {{ Array.from(authorName(comment))[0] }}
            </a-avatar>
            <div class="comment-body">
              <header class="comment-meta">
                <strong>{{ authorName(comment) }}</strong>
                <CommunityTime :value="comment.createTime" />
              </header>
              <p class="comment-text">{{ comment.content }}</p>
              <button
                type="button"
                class="comment-like"
                :aria-pressed="comment.likedByMe"
                :aria-label="(comment.likedByMe ? '取消点赞评论' : '点赞评论') + ' ' + comment.likeCount"
                :disabled="liking.has(comment.id)"
                @click="toggleLike(comment)"
              >
                <LikeFilled v-if="comment.likedByMe" aria-hidden="true" />
                <LikeOutlined v-else aria-hidden="true" />
                <span>{{ comment.likeCount }}</span>
              </button>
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
          v-if="total > pageSize"
          class="community-pagination"
          :current="pageNum"
          :page-size="pageSize"
          :total="total"
          :show-size-changer="false"
          :show-less-items="true"
          responsive
          @change="changePage"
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

.comments-header {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 16px;
}

.comments-heading {
  font-size: 17px;
}

.comment-sorts {
  display: flex;
  gap: 4px;
}

.comment-sorts button,
.comment-like {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 34px;
  padding-inline: 10px;
  border: 0;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text-secondary);
  font: inherit;
  font-size: 13px;
  cursor: pointer;
}

.comment-sorts button[aria-pressed='true'],
.comment-like[aria-pressed='true'],
.comment-sorts button:hover,
.comment-like:hover {
  color: var(--color-primary);
  background: var(--color-accent-soft);
}

.comment-like:disabled {
  opacity: 0.6;
  cursor: wait;
}

.comment-like {
  margin-top: 4px;
}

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
