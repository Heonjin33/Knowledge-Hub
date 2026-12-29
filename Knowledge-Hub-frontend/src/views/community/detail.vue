<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ArrowLeftOutlined } from '@ant-design/icons-vue'
import { getCommunityPost } from '@/api'
import type { CommunityPostVO } from '@/types'
import { ApiError } from '@/utils/request'
import PostCard from './PostCard.vue'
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
    <PostCard
      v-else-if="post"
      :key="post.id"
      :post="post"
      @updated="post = $event"
      @removed="returnToFeed"
    />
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
