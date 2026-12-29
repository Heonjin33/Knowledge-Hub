<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ArrowLeftOutlined } from '@ant-design/icons-vue'
import { getCommunityPost, reportCommunityPostView } from '@/api'
import type { CommunityPostUpdate, CommunityPostVO } from '@/types'
import { ApiError } from '@/utils/request'
import PostCard from './PostCard.vue'
import PostComments from './PostComments.vue'
import './controls.css'

const route = useRoute()
const router = useRouter()
const backTo = computed(() => ({ name: 'Community', query: route.query }))
const heading = ref<HTMLElement>()
const post = ref<CommunityPostVO | null>(null)
const loading = ref(true)
const loadError = ref('')
const unavailable = ref(false)
let requestVersion = 0

async function loadPost() {
  const version = ++requestVersion
  const postId = String(route.params.postId)
  post.value = null
  loading.value = true
  loadError.value = ''
  unavailable.value = false
  try {
    const result = await getCommunityPost(postId)
    if (version === requestVersion) post.value = result
  } catch (error) {
    if (version !== requestVersion) return
    unavailable.value = error instanceof ApiError && error.code === 40400
    loadError.value = unavailable.value ? '帖子已删除或不存在' :
      error instanceof Error ? error.message : '动态加载失败，请重试'
  } finally {
    if (version === requestVersion) loading.value = false
  }

  const openedPost = post.value
  if (version !== requestVersion || !openedPost) return
  // 等内容渲染后再上报。过期的详情请求和页内互动都不会触发上报。
  await nextTick()
  if (version === requestVersion && post.value?.id === openedPost.id) {
    void recordView(openedPost.id, version)
  }
}

function updatePost(id: string, changes: CommunityPostUpdate) {
  if (post.value?.id === id) post.value = { ...post.value, ...changes }
}

function updateCommentCount(id: string, commentCount: string) {
  updatePost(id, { commentCount })
}

function showUnavailable(id: string) {
  if (post.value?.id !== id) return
  requestVersion++
  post.value = null
  unavailable.value = true
  loadError.value = '帖子已删除或不存在'
}

async function recordView(id: string, version: number) {
  try {
    const result = await reportCommunityPostView(id)
    if (version === requestVersion) updatePost(id, result)
  } catch (error) {
    if (version !== requestVersion) return
    if (error instanceof ApiError && error.code === 40400) {
      showUnavailable(id)
      return
    }
    if (error instanceof ApiError && error.code === 40100) return

    // 上报失败时服务端可能已经记数，只读取最新计数，避免重发累加请求。
    try {
      const { viewCount } = await getCommunityPost(id)
      if (version === requestVersion) updatePost(id, { viewCount })
    } catch (refreshError) {
      if (version === requestVersion && refreshError instanceof ApiError && refreshError.code === 40400) {
        showUnavailable(id)
      }
    }
  }
}

watch(() => route.params.postId, () => void loadPost(), { immediate: true })
onBeforeUnmount(() => { requestVersion++ })
onMounted(() => {
  window.scrollTo(0, 0)
  heading.value?.focus({ preventScroll: true })
})

function returnToFeed() {
  void router.replace(backTo.value)
}
</script>

<template>
  <div class="community-detail">
    <header class="detail-heading">
      <RouterLink :to="backTo" class="back-link">
        <ArrowLeftOutlined aria-hidden="true" /> 返回广场
      </RouterLink>
      <h1 ref="heading" class="page-title" tabindex="-1">动态详情</h1>
    </header>

    <div v-if="loading" class="detail-state" role="status" aria-label="正在加载动态">
      <a-skeleton avatar active :paragraph="{ rows: 3 }" />
    </div>
    <div v-else-if="loadError" class="detail-state detail-error">
      <p role="alert">{{ loadError }}</p>
      <a-button v-if="!unavailable" class="community-button" @click="loadPost">重试</a-button>
    </div>
    <template v-else-if="post">
      <PostCard :key="`post-${post.id}`" :post="post" @updated="updatePost" @removed="returnToFeed" />
      <PostComments
        :key="`comments-${post.id}`"
        :post-id="post.id"
        :comment-count="post.commentCount"
        @count-changed="updateCommentCount"
        @unavailable="showUnavailable"
      />
    </template>
  </div>
</template>

<style scoped>
.community-detail {
  display: grid;
  min-width: 0;
  gap: 16px;
}

.detail-heading {
  display: grid;
  justify-items: start;
  gap: 4px;
}

.back-link {
  display: inline-flex;
  min-height: var(--nav-item-height);
  align-items: center;
  gap: 8px;
  color: var(--color-primary);
  font-size: var(--nav-item-font-size);
  font-weight: 600;
}

.back-link:hover {
  text-decoration: underline;
}

.detail-state {
  min-width: 0;
  padding: clamp(16px, 4vw, 24px);
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
  background: var(--color-bg-white);
}

.detail-error {
  display: grid;
  min-height: 130px;
  align-content: center;
  justify-items: center;
  gap: 12px;
  color: var(--color-text-secondary);
  text-align: center;
  overflow-wrap: anywhere;
}
</style>
