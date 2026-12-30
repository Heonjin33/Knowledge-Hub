<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate, RouterLink, useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { createCommunityPost, getCommunityPost, updateCommunityPost } from '@/api'
import type { CommunityPostWrite } from '@/types'
import { ApiError } from '@/utils/request'
import { inspectCommunityImages, MAX_ARTICLE_IMAGES } from './communityMarkdown'
import MarkdownEditor from './MarkdownEditor.vue'
import './controls.css'

const MAX_TITLE = 100
const MAX_BODY = 20_000
const trimWhitespace = /^[\p{White_Space}\u001c-\u001f]+|[\p{White_Space}\u001c-\u001f]+$/gu
const route = useRoute()
const router = useRouter()
const postId = computed(() => typeof route.params.postId === 'string' ? route.params.postId : '')
const editing = computed(() => Boolean(postId.value))
const detailTo = computed(() => ({
  name: 'CommunityPostDetail', params: { postId: postId.value }, query: route.query,
}))

const title = ref('')
const source = ref('')
const initialTitle = ref('')
const initialSource = ref('')
const loading = ref(false)
const loadError = ref('')
const saving = ref(false)
const submitError = ref('')
const expired = ref(false)
const uploadBlocked = ref(false)
let requestVersion = 0

const normalizedTitle = computed(() => title.value.replace(trimWhitespace, ''))
const titleLength = computed(() => Array.from(normalizedTitle.value).length)
const bodyLength = computed(() => Array.from(source.value).length)
const hasBody = computed(() => /[^\p{White_Space}\u001c-\u001f]/u.test(source.value))
const images = computed(() => inspectCommunityImages(source.value))
const titleError = computed(() => {
  if (titleLength.value > MAX_TITLE) return '标题最多 100 字'
  if (/[\n\r\v\f\u0085\u2028\u2029]/u.test(normalizedTitle.value)) return '标题必须为单行'
  return ''
})
const bodyError = computed(() => {
  if (bodyLength.value > MAX_BODY) return '正文过长，请缩短后再提交'
  if (images.value.count > MAX_ARTICLE_IMAGES) return '每篇文章最多插入 20 处图片引用'
  if (images.value.invalid) return '请通过「插入图片」上传正文图片'
  return ''
})
const canSave = computed(() => titleLength.value > 0 && hasBody.value && !titleError.value && !bodyError.value
  && !uploadBlocked.value && !saving.value && !loading.value && !loadError.value)
const dirty = computed(() => title.value !== initialTitle.value || source.value !== initialSource.value)

async function loadArticle(id: string) {
  const version = ++requestVersion
  title.value = initialTitle.value = ''
  source.value = initialSource.value = ''
  loadError.value = submitError.value = ''
  expired.value = uploadBlocked.value = false
  loading.value = Boolean(id)
  if (!id) return
  try {
    const result = await getCommunityPost(id)
    if (version !== requestVersion) return
    if (!result.canEdit) throw new Error('当前账号没有编辑这篇文章的权限')
    if (result.contentFormat !== 'MARKDOWN') throw new Error('这条动态请在帖子卡片内编辑')
    title.value = initialTitle.value = result.title ?? ''
    source.value = initialSource.value = result.content
  } catch (error) {
    if (version === requestVersion) {
      loadError.value = error instanceof Error ? error.message : '文章加载失败，请重试'
    }
  } finally {
    if (version === requestVersion) loading.value = false
  }
}

watch(postId, id => void loadArticle(id), { immediate: true })
watch([title, source], () => { submitError.value = '' })

async function save() {
  if (!canSave.value) return
  saving.value = true
  submitError.value = ''
  expired.value = false
  const id = postId.value
  const body: CommunityPostWrite = { contentFormat: 'MARKDOWN', title: normalizedTitle.value, content: source.value }
  try {
    const result = id ? await updateCommunityPost(id, body) : await createCommunityPost(body)
    initialTitle.value = title.value
    initialSource.value = source.value
    saving.value = false
    message.success(id ? '文章已更新' : '文章已发布')
    await router.replace({ name: 'CommunityPostDetail', params: { postId: result.id }, query: route.query })
  } catch (error) {
    expired.value = error instanceof ApiError && error.code === 40100
    submitError.value = expired.value ? '登录已过期。重新登录后可继续提交当前内容。'
      : error instanceof Error ? error.message : '文章保存失败，请重试'
  } finally {
    saving.value = false
  }
}

function confirmLeave() {
  if (saving.value) return false
  return !dirty.value || window.confirm('文章有未保存的内容，确定离开吗？')
}

function beforeUnload(event: BeforeUnloadEvent) {
  if (dirty.value || saving.value) {
    event.preventDefault()
    event.returnValue = ''
  }
}

onBeforeRouteLeave(confirmLeave)
onBeforeRouteUpdate((to, from) => to.params.postId === from.params.postId || confirmLeave())
onMounted(() => window.addEventListener('beforeunload', beforeUnload))
onBeforeUnmount(() => {
  requestVersion++
  window.removeEventListener('beforeunload', beforeUnload)
})
</script>

<template>
  <main class="article-page" :aria-label="editing ? '编辑文章' : '写文章'">
    <div v-if="loading" class="article-state" aria-label="正在加载文章" aria-busy="true">
      <a-skeleton active :paragraph="{ rows: 4 }" />
    </div>
    <div v-else-if="loadError" class="article-state">
      <p class="field-error" role="alert">{{ loadError }}</p>
      <a-button class="community-button" @click="loadArticle(postId)">重试</a-button>
    </div>

    <form v-else class="article-form" @submit.prevent="save">
      <header class="article-titlebar">
        <input
          id="article-title"
          v-model="title"
          class="article-title-input"
          type="text"
          aria-label="标题"
          placeholder="请输入文章标题…"
          :readonly="saving"
          :aria-invalid="Boolean(titleError)"
          :aria-describedby="titleError ? 'article-title-error' : undefined"
        />
        <div class="article-actions">
          <RouterLink v-if="editing" :to="detailTo" class="cancel-edit">取消</RouterLink>
          <a-button class="community-button" type="primary" html-type="submit" :loading="saving" :disabled="!canSave">
            {{ editing ? '保存修改' : '发布文章' }}
          </a-button>
        </div>
      </header>
      <MarkdownEditor
        v-model="source"
        :busy="saving"
        @upload-state="blocked => uploadBlocked = blocked"
      />
      <footer class="article-status">
        <span>正文 {{ bodyLength.toLocaleString('zh-CN') }} 字</span>
        <p v-if="titleError" id="article-title-error" class="field-error" role="alert">{{ titleError }}</p>
        <p v-if="bodyError" class="field-error" role="alert">{{ bodyError }}</p>
        <p v-else-if="uploadBlocked">请完成或移除未上传的图片后再提交。</p>
        <p v-if="submitError" role="alert" class="field-error">
          {{ submitError }}
          <a v-if="expired" href="/login" target="_blank" rel="noopener">在新标签页登录</a>
        </p>
      </footer>
    </form>
  </main>
</template>

<style scoped>
.article-page {
  height: 100dvh;
  min-width: 0;
  background: var(--color-bg-white);
}

.article-form {
  display: grid;
  grid-template-rows: auto minmax(0, 1fr) auto;
  height: 100%;
  min-width: 0;
}

.article-titlebar {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: clamp(6px, 2vw, 24px);
  padding: 10px clamp(12px, 2.2vw, 36px);
  border-bottom: 1px solid var(--color-border-light);
}

.article-title-input {
  flex: 1;
  min-width: 0;
  padding: 8px 0;
  border: 0;
  background: transparent;
  color: var(--color-text-primary);
  font: inherit;
  font-size: clamp(18px, 2vw, 28px);
  font-weight: 700;
}

.article-title-input::placeholder { color: var(--color-text-light); opacity: 0.8; }
.article-title-input:focus-visible { outline-offset: 2px; }
.article-actions { display: flex; align-items: center; gap: 12px; }
.article-actions { flex: none; }
.cancel-edit { color: var(--color-text-secondary); white-space: nowrap; }

.article-status {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 16px;
  min-height: 36px;
  padding: 6px clamp(12px, 2.2vw, 36px);
  border-top: 1px solid var(--color-border-light);
  background: var(--color-bg-gray);
  color: var(--color-text-secondary);
  font-size: 12px;
}

.article-status p { margin: 0; }
.field-error { color: var(--color-error); }
.field-error a { margin-inline-start: 8px; text-decoration: underline; }
.article-state { max-width: 620px; margin-inline: auto; padding: clamp(16px, 4vw, 48px); }
.article-state .community-button { margin-top: 12px; }
</style>
