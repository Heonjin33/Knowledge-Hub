<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getCommunityPost, reportCommunityPostView } from '@/api'
import type { CommunityPostDetailVO, CommunityPostUpdate } from '@/types'
import { ApiError } from '@/utils/request'
import ArticleAssistant from './ArticleAssistant.vue'
import ArticleOutline from './ArticleOutline.vue'
import PostCard from './PostCard.vue'
import PostComments from './PostComments.vue'
import { renderCommunityMarkdown } from './communityMarkdown'
import './controls.css'

const route = useRoute()
const router = useRouter()
const backTo = computed(() => ({ name: 'Community', query: route.query }))
const heading = ref<HTMLElement>()
const reader = ref<HTMLElement>()
const post = ref<CommunityPostDetailVO | null>(null)
const postRegion = ref<HTMLElement>()
const assistantOpen = ref(false)
const articleSource = computed(() => post.value?.contentFormat === 'MARKDOWN' ? post.value.content : null)
const article = computed(() => articleSource.value === null ? null : renderCommunityMarkdown(articleSource.value))
const loading = ref(true)
const loadError = ref('')
const unavailable = ref(false)
let requestVersion = 0

async function loadPost() {
  const version = ++requestVersion
  const postId = String(route.params.postId)
  assistantOpen.value = false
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

function showUnavailable(id: string) {
  if (post.value?.id !== id) return
  requestVersion++
  assistantOpen.value = false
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
watch(assistantOpen, async open => {
  const pane = reader.value
  const currentPost = post.value?.id
  if (!pane || !currentPost) return

  const readingTop = document.querySelector('.site-header')?.getBoundingClientRect().bottom ?? 0
  const blocks = pane.querySelectorAll<HTMLElement>('.page-title, .post-card .article-title, .post-markdown > *, .detail-comments')
  const anchor = Array.from(blocks).find(block => block.getBoundingClientRect().bottom > readingTop)
  const offset = anchor ? anchor.getBoundingClientRect().top - readingTop : 0
  const scrollTop = open ? window.scrollY : pane.scrollTop

  await nextTick()
  if (post.value?.id !== currentPost || assistantOpen.value !== open) return

  // Preserve the visible block across the width change and the switch of scroll containers.
  if (open) window.scrollTo(0, 0)
  const currentScroll = open ? pane.scrollTop : window.scrollY
  const target = anchor?.isConnected ? currentScroll + anchor.getBoundingClientRect().top - readingTop - offset : scrollTop
  if (open) pane.scrollTop = target
  else window.scrollTo(0, target)
})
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
  <div class="detail-layout" :class="{ 'detail-layout--assistant-open': assistantOpen }">
    <section ref="reader" class="detail-reader" aria-labelledby="community-detail-title" :tabindex="assistantOpen ? 0 : undefined">
      <div class="community-detail" :class="{ 'community-detail--with-outline': article?.headings.length }">
        <h1 id="community-detail-title" ref="heading" class="page-title" tabindex="-1">动态详情</h1>
        <div v-if="loading" class="detail-state" role="status" aria-label="正在加载动态">
          <a-skeleton avatar active :paragraph="{ rows: 3 }" />
        </div>
        <div v-else-if="loadError" class="detail-state detail-error">
          <p role="alert">{{ loadError }}</p>
          <a-button v-if="!unavailable" class="community-button" @click="loadPost">重试</a-button>
        </div>
        <template v-else-if="post">
          <div ref="postRegion" class="detail-post">
            <PostCard
              :key="`post-${post.id}`"
              :post="post"
              :article-html="article?.html"
              @updated="updatePost"
              @removed="returnToFeed"
            />
            <ArticleOutline
              v-if="article?.headings.length && postRegion"
              :key="`outline-${post.id}`"
              :headings="article.headings"
              :region="postRegion"
              :scroll-container="assistantOpen ? reader : undefined"
            />
          </div>
          <PostComments
            :key="`comments-${post.id}`"
            class="detail-comments"
            :post-id="post.id"
            :comment-count="post.commentCount"
            @updated="updatePost"
            @unavailable="showUnavailable"
          />
        </template>
      </div>
    </section>
    <ArticleAssistant
      v-if="post && article"
      :key="post.id"
      v-model:open="assistantOpen"
      :post-id="post.id"
      :title="post.title ?? undefined"
      :region="postRegion"
      :scroll-container="assistantOpen ? reader : undefined"
    />
  </div>
</template>

<style scoped>
.detail-layout--assistant-open {
  display: grid;
  grid-template-columns: minmax(0, 1fr) clamp(330px, 25vw, 460px);
  grid-template-rows: minmax(0, 1fr);
  height: 100%;
}

.detail-reader {
  container-type: inline-size;
  min-width: 0;
}

.detail-layout--assistant-open > .detail-reader {
  --article-heading-offset: 18px;
  --article-outline-height: calc(100dvh - var(--header-height) - 36px);
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: 32px var(--page-gutter);
}

.community-detail {
  display: grid;
  min-width: 0;
  max-width: 1408px;
  margin-inline: auto;
  gap: 16px;
}

.community-detail--with-outline {
  grid-template-columns: minmax(0, 1fr) clamp(190px, 27%, 320px);
  column-gap: clamp(16px, 2vw, 24px);
}

.community-detail > .page-title {
  margin: 0;
}

.community-detail--with-outline > .page-title,
.community-detail--with-outline > .detail-post {
  grid-column: 1 / -1;
}

.community-detail--with-outline > .detail-post {
  display: grid;
  grid-template-columns: subgrid;
  align-items: start;
  row-gap: 16px;
}

.detail-comments {
  grid-column: 1;
}

@container (max-width: 712px) {
  .community-detail--with-outline {
    grid-template-columns: minmax(0, 1fr);
  }

  .detail-post > .article-outline {
    grid-row: 1;
  }

  .detail-layout--assistant-open .detail-post > .article-outline {
    position: static;
    max-height: 11rem;
  }
}

@media (max-width: 840px) {
  .detail-layout--assistant-open {
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: minmax(0, 44fr) minmax(0, 56fr);
  }

  .detail-layout--assistant-open > .detail-reader {
    padding-block: 20px;
  }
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
