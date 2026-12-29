<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { createCommunityPost, listCommunityPosts } from '@/api'
import type { CommunityPostScope, CommunityPostUpdate, CommunityPostVO } from '@/types'
import PostCard from './PostCard.vue'
import PostForm from './PostForm.vue'
import './controls.css'

const PAGE_SIZE = 10
const MAX_PAGE_NUM = 2_147_483_647
const scopes = [
  { value: 'all', label: '全部动态' },
  { value: 'mine', label: '我的动态' },
] as const

const route = useRoute()
const router = useRouter()
const scope = computed<CommunityPostScope>(() => route.query.scope === 'mine' ? 'mine' : 'all')
const pageNum = computed(() => {
  const page = Number(route.query.page)
  return Number.isInteger(page) && page >= 1 && page <= MAX_PAGE_NUM ? page : 1
})

const posts = ref<CommunityPostVO[]>([])
const total = ref(0)
const loading = ref(true)
const loadError = ref('')
const feed = ref<HTMLElement>()
const draft = ref('')
const publishing = ref(false)
const publishError = ref('')
// 快速切换筛选或页码时，只使用最后一次请求的结果。
let requestVersion = 0
let active = true

function feedLocation(nextScope: CommunityPostScope, nextPage: number) {
  return {
    name: 'Community',
    query: {
      scope: nextScope === 'mine' ? nextScope : undefined,
      page: nextPage > 1 ? String(nextPage) : undefined,
    },
  }
}

async function loadPosts() {
  const version = ++requestVersion
  const requestedScope = scope.value
  const requestedPage = pageNum.value
  loading.value = true
  loadError.value = ''
  try {
    const page = await listCommunityPosts({ scope: requestedScope, pageNum: requestedPage, pageSize: PAGE_SIZE })
    if (version !== requestVersion) return

    // 删除末页最后一条动态或访问旧页码时，回到有效页。
    const lastPage = Math.max(1, Number(page.pages))
    if (requestedPage > lastPage) {
      await router.replace(feedLocation(requestedScope, lastPage))
      return
    }
    posts.value = page.records
    total.value = Number(page.total)
  } catch (error) {
    if (version === requestVersion) {
      loadError.value = error instanceof Error ? error.message : '动态加载失败，请重试'
    }
  } finally {
    if (version === requestVersion) loading.value = false
  }
}

watch([scope, pageNum], () => void loadPosts(), { immediate: true })
onBeforeUnmount(() => {
  active = false
  requestVersion++
})

function changeScope(nextScope: CommunityPostScope) {
  if (nextScope !== scope.value) void router.push(feedLocation(nextScope, 1))
}

async function changePage(nextPage: number) {
  await router.push(feedLocation(scope.value, nextPage))
  await nextTick()
  feed.value?.focus({ preventScroll: true })
  feed.value?.scrollIntoView({ block: 'start' })
}

async function publish(content: string) {
  if (publishing.value) return
  publishing.value = true
  publishError.value = ''
  try {
    await createCommunityPost(content)
    if (!active) return
    draft.value = ''
    message.success('动态已发布')
    if (pageNum.value === 1) {
      await loadPosts()
    } else {
      await router.replace(feedLocation(scope.value, 1))
    }
  } catch (error) {
    publishError.value = error instanceof Error ? error.message : '发布失败，请重试'
  } finally {
    publishing.value = false
  }
}

function updatePost(id: string, changes: CommunityPostUpdate) {
  posts.value = posts.value.map(post => post.id === id ? { ...post, ...changes } : post)
}

function refreshAfterRemoval(id: string) {
  posts.value = posts.value.filter(post => post.id !== id)
  void loadPosts()
}
</script>

<template>
  <div class="community-page">
    <header class="community-heading">
      <h1 class="page-title">动态广场</h1>
    </header>

    <section class="composer" aria-label="发布动态">
      <PostForm
        v-model="draft"
        input-id="community-composer"
        label="发布动态"
        submit-label="发布"
        placeholder="想分享些什么？"
        :busy="publishing"
        :error="publishError"
        @submit="publish"
        @update:model-value="publishError = ''"
      />
    </section>

    <section ref="feed" class="feed" aria-label="动态列表" tabindex="-1">
      <div class="feed-filters" role="group" aria-label="动态筛选">
        <button
          v-for="filter in scopes"
          :key="filter.value"
          type="button"
          :aria-pressed="scope === filter.value"
          @click="changeScope(filter.value)"
        >
          {{ filter.label }}
        </button>
      </div>

      <div :aria-busy="loading" class="feed-content">
        <div v-if="loading" class="feed-state" role="status" aria-label="正在加载动态">
          <a-skeleton avatar active :paragraph="{ rows: 2 }" />
        </div>
        <div v-else-if="loadError" class="feed-state status-panel">
          <p role="alert">{{ loadError }}</p>
          <a-button class="community-button" @click="loadPosts">重试</a-button>
        </div>
        <div v-else-if="posts.length === 0" class="feed-state status-panel">
          <p>{{ scope === 'mine' ? '你还没有发布动态' : '暂时还没有动态' }}</p>
        </div>
        <template v-else>
          <PostCard
            v-for="post in posts"
            :key="post.id"
            :post="post"
            :detail-to="{ name: 'CommunityPostDetail', params: { postId: post.id }, query: route.query }"
            @updated="updatePost"
            @removed="refreshAfterRemoval"
          />
          <div v-if="total > PAGE_SIZE" class="feed-pagination">
            <a-pagination
              class="community-pagination"
              :current="pageNum"
              :page-size="PAGE_SIZE"
              :total="total"
              :show-size-changer="false"
              :show-less-items="true"
              responsive
              @change="changePage"
            />
          </div>
        </template>
      </div>
    </section>
  </div>
</template>

<style scoped>
.community-page {
  display: grid;
  min-width: 0;
  gap: 20px;
}

.community-heading {
  padding-top: 4px;
}

.composer,
.feed-state {
  min-width: 0;
  padding: clamp(16px, 4vw, 24px);
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
  background: var(--color-bg-white);
}

.feed {
  min-width: 0;
  scroll-margin-top: calc(var(--header-height) + 12px);
}

.feed-filters {
  display: flex;
  gap: 6px;
  margin-bottom: 14px;
  border-bottom: 1px solid var(--color-border);
}

.feed-filters button {
  height: var(--nav-item-height);
  padding-inline: var(--nav-item-padding);
  border: 0;
  border-bottom: 2px solid transparent;
  border-radius: var(--radius-sm) var(--radius-sm) 0 0;
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
  font: inherit;
  font-size: var(--nav-item-font-size);
}

.feed-filters button[aria-pressed='true'] {
  border-color: var(--color-primary);
  color: var(--color-primary);
  font-weight: 600;
}

.feed-filters button:hover {
  background: var(--color-accent-soft);
}

.feed-content {
  display: grid;
  gap: 12px;
}

.status-panel {
  display: flex;
  min-height: 130px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  color: var(--color-text-secondary);
  text-align: center;
  overflow-wrap: anywhere;
}

.feed-pagination {
  display: flex;
  justify-content: center;
  padding-block: 10px;
}

@media (max-width: 640px) {
  .community-page {
    gap: 14px;
  }
}
</style>
