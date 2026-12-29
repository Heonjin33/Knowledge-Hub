<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink, type RouteLocationRaw } from 'vue-router'
import {
  CommentOutlined,
  DeleteOutlined,
  EditOutlined,
  EllipsisOutlined,
  EyeOutlined,
  LikeFilled,
  LikeOutlined,
} from '@ant-design/icons-vue'
import { message } from 'ant-design-vue'
import dayjs from 'dayjs'
import { deleteCommunityPost, setCommunityPostLiked, updateCommunityPost } from '@/api'
import type { CommunityPostUpdate, CommunityPostVO } from '@/types'
import { ApiError } from '@/utils/request'
import PostForm from './PostForm.vue'

const props = defineProps<{
  post: CommunityPostVO
  detailTo?: RouteLocationRaw
}>()
const emit = defineEmits<{
  updated: [id: string, changes: CommunityPostUpdate]
  removed: [id: string]
}>()

const authorName = computed(() => props.post.authorNickname?.trim() || '用户')
const authorInitial = computed(() => Array.from(authorName.value)[0])
const publishedAt = computed(() => dayjs(props.post.createTime).format('YYYY-MM-DD HH:mm'))
const canManage = computed(() => props.post.canEdit || props.post.canDelete)
const editOpen = ref(false)
const editContent = ref('')
const editError = ref('')
const editing = ref(false)
const deleteOpen = ref(false)
const deleteError = ref('')
const deleting = ref(false)
const changingLike = ref(false)

function openEdit() {
  if (!props.post.canEdit) return
  editContent.value = props.post.content
  editError.value = ''
  editOpen.value = true
}

function closeEdit() {
  if (!editing.value) editOpen.value = false
}

function openDelete() {
  if (!props.post.canDelete) return
  deleteError.value = ''
  deleteOpen.value = true
}

function closeDelete() {
  if (!deleting.value) deleteOpen.value = false
}

function removeUnavailablePost(error: unknown) {
  if (!(error instanceof ApiError) || error.code !== 40400) return false
  message.info('帖子已删除或不存在')
  emit('removed', props.post.id)
  return true
}

async function saveEdit(content: string) {
  if (!props.post.canEdit || editing.value) return
  editing.value = true
  editError.value = ''
  try {
    const { id, content: savedContent, updateTime, authorNickname, authorAvatar, canEdit, canDelete } =
      await updateCommunityPost(props.post.id, content)
    editOpen.value = false
    // 编辑响应仅更新帖子资料，避免覆盖其他互动刚返回的计数。
    emit('updated', id, { content: savedContent, updateTime, authorNickname, authorAvatar, canEdit, canDelete })
    message.success('修改已保存')
  } catch (error) {
    if (!removeUnavailablePost(error)) {
      editError.value = error instanceof Error ? error.message : '保存失败，请重试'
    }
  } finally {
    editing.value = false
  }
}

async function confirmDelete() {
  if (!props.post.canDelete || deleting.value) return
  deleting.value = true
  deleteError.value = ''
  try {
    const deleted = await deleteCommunityPost(props.post.id)
    if (!deleted) throw new Error('删除失败，请重试')
    deleteOpen.value = false
    emit('removed', props.post.id)
    message.success('动态已删除')
  } catch (error) {
    if (!removeUnavailablePost(error)) {
      deleteError.value = error instanceof Error ? error.message : '删除失败，请重试'
    }
  } finally {
    deleting.value = false
  }
}

async function toggleLike() {
  if (changingLike.value) return
  const { id, likedByMe } = props.post
  changingLike.value = true
  try {
    const result = await setCommunityPostLiked(id, !likedByMe)
    emit('updated', id, result)
  } catch (error) {
    if (!removeUnavailablePost(error)) {
      message.error(error instanceof Error ? error.message : '点赞状态更新失败，请重试')
    }
  } finally {
    changingLike.value = false
  }
}
</script>

<template>
  <article class="post-card" :class="{ 'has-menu': canManage }">
    <component
      :is="detailTo ? RouterLink : 'div'"
      :to="detailTo"
      :target="detailTo ? '_blank' : undefined"
      :rel="detailTo ? 'noopener' : undefined"
      :aria-label="detailTo ? `在新标签页打开${authorName}于${publishedAt}发布的动态` : undefined"
      class="post-body"
    >
      <header class="post-header">
        <a-avatar :src="post.authorAvatar || undefined" :size="42" class="post-avatar" aria-hidden="true">
          {{ authorInitial }}
        </a-avatar>
        <div class="author-meta">
          <h2 class="post-author">{{ authorName }}</h2>
          <time :datetime="post.createTime">{{ publishedAt }}</time>
        </div>
      </header>

      <p class="post-content" :class="{ 'post-preview': detailTo }">{{ post.content }}</p>
    </component>

    <footer class="post-interactions">
      <button
        type="button"
        class="post-stat post-action"
        :aria-pressed="post.likedByMe"
        :title="post.likedByMe ? '取消点赞' : '点赞'"
        :disabled="changingLike"
        @click="toggleLike"
      >
        <LikeFilled v-if="post.likedByMe" aria-hidden="true" />
        <LikeOutlined v-else aria-hidden="true" />
        <span>点赞 {{ post.likeCount }}</span>
      </button>
      <RouterLink v-if="detailTo" :to="detailTo" target="_blank" rel="noopener" class="post-stat post-action">
        <CommentOutlined aria-hidden="true" />
        <span>评论 {{ post.commentCount }}</span>
      </RouterLink>
      <a v-else href="#community-comments" class="post-stat post-action">
        <CommentOutlined aria-hidden="true" />
        <span>评论 {{ post.commentCount }}</span>
      </a>
      <span class="post-stat post-views">
        <EyeOutlined aria-hidden="true" />
        <span>阅览 {{ post.viewCount }}</span>
      </span>
    </footer>

    <a-dropdown v-if="canManage" :trigger="['click']" placement="bottomRight">
      <button type="button" class="post-menu" aria-haspopup="menu" :aria-label="`${authorName}的动态操作`">
        <EllipsisOutlined aria-hidden="true" />
      </button>
      <template #overlay>
        <a-menu class="community-menu">
          <a-menu-item v-if="post.canEdit" key="edit" @click="openEdit">
            <EditOutlined aria-hidden="true" /> 编辑
          </a-menu-item>
          <a-menu-item v-if="post.canDelete" key="delete" danger @click="openDelete">
            <DeleteOutlined aria-hidden="true" /> 删除
          </a-menu-item>
        </a-menu>
      </template>
    </a-dropdown>

    <a-modal
      v-if="post.canEdit"
      :open="editOpen"
      title="编辑动态"
      :footer="null"
      :closable="!editing"
      :keyboard="!editing"
      :mask-closable="!editing"
      @cancel="closeEdit"
    >
      <PostForm
        v-model="editContent"
        :input-id="`edit-post-${post.id}`"
        label="正文"
        submit-label="保存修改"
        :busy="editing"
        :error="editError"
        @submit="saveEdit"
        @update:model-value="editError = ''"
      >
        <template #secondary>
          <a-button class="community-button" :disabled="editing" @click="closeEdit">取消</a-button>
        </template>
      </PostForm>
    </a-modal>

    <a-modal
      v-if="post.canDelete"
      :open="deleteOpen"
      title="删除这条动态？"
      ok-text="删除动态"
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
      <p>删除后，所有用户都无法再查看这条动态。</p>
      <p v-if="deleteError" class="delete-error" role="alert">{{ deleteError }}</p>
    </a-modal>
  </article>
</template>

<style scoped>
.post-card {
  --post-padding: clamp(16px, 4vw, 24px);
  position: relative;
  min-width: 0;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
  background: var(--color-bg-white);
}

.post-body {
  display: block;
  padding: var(--post-padding);
  border-radius: inherit;
  color: inherit;
  text-decoration: none;
}

a.post-body {
  transition: background-color var(--ease-ui);
}

a.post-body:hover {
  background: var(--color-bg-gray);
  color: inherit;
  text-decoration: none;
}

.post-header {
  display: flex;
  gap: 12px;
  align-items: center;
}

.has-menu .post-header {
  padding-inline-end: calc(var(--nav-item-height) + 12px);
}

.post-avatar {
  flex: none;
  background: var(--color-accent-soft);
  color: var(--color-primary);
  font-weight: 600;
}

.author-meta {
  flex: 1;
  min-width: 0;
}

.post-author {
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: 16px;
  font-weight: 600;
  line-height: 1.4;
  text-overflow: ellipsis;
  text-wrap: nowrap;
}

.post-header time {
  color: var(--color-text-light);
  font-size: 13px;
}

.post-menu {
  position: absolute;
  inset-block-start: var(--post-padding);
  inset-inline-end: var(--post-padding);
  display: inline-grid;
  width: var(--nav-item-height);
  height: var(--nav-item-height);
  place-items: center;
  border: 0;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
  font-size: 18px;
}

.post-menu:hover {
  background: var(--color-bg-gray);
  color: var(--color-primary);
}

.post-content {
  margin-top: 16px;
  color: var(--color-text-primary);
  line-height: 1.7;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.post-preview {
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 7;
}

.post-interactions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 12px;
  margin-inline: var(--post-padding);
  padding-block: 7px;
  border-top: 1px solid var(--color-border-light);
}

.post-stat {
  display: inline-flex;
  min-height: var(--nav-item-height);
  align-items: center;
  gap: 6px;
  padding-inline: 8px;
  color: var(--color-text-secondary);
  font: inherit;
  font-size: 13px;
}

.post-action {
  border: 0;
  border-radius: var(--radius-md);
  background: transparent;
  cursor: pointer;
  text-decoration: none;
}

.post-action:hover,
.post-action[aria-pressed='true'] {
  background: var(--color-accent-soft);
  color: var(--color-primary);
  text-decoration: none;
}

.post-action:disabled {
  opacity: 0.65;
  cursor: wait;
}

.post-views {
  color: var(--color-text-light);
}

.delete-error {
  margin-top: 8px;
  color: var(--color-error);
  overflow-wrap: anywhere;
}
</style>
