<script setup lang="ts">
import { MessageOutlined } from '@ant-design/icons-vue'
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, shallowRef } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { askArticleAssistant, type ArticleQuestion } from '@/api/articleAssistant'
import { useUserStore } from '@/stores/user'
import { ApiError } from '@/utils/request'
import MarkdownContent from './MarkdownContent.vue'
import { renderCommunityMarkdown } from './communityMarkdown'

const props = defineProps<{ postId: string; title?: string; region?: HTMLElement }>()
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

interface AssistantTurn {
  input: ArticleQuestion
  answer: string
  status: 'streaming' | 'done' | 'stopped' | 'error'
  error?: string
  needsLogin?: boolean
}

const QUESTION_LIMIT = 1_000
const SELECTION_LIMIT = 2_000
const DEFAULT_QUESTION = '请结合文章解释这段文字。'
const drawerOpen = ref(false)
const narrow = ref(false)
const entry = ref<HTMLButtonElement>()
const selectionButton = ref<HTMLButtonElement>()
const selection = ref<{ text: string; x: number; y: number }>()
const focusedInput = ref<HTMLTextAreaElement>()
const scrollRegion = ref<HTMLElement>()
const question = ref('')
const quote = ref('')
const validation = ref('')
const turns = ref<AssistantTurn[]>([])
const active = shallowRef<{ controller: AbortController; turn: AssistantTurn }>()
const quoteTooLong = computed(() => Array.from(quote.value).length > SELECTION_LIMIT)
let viewport: MediaQueryList
let frame = 0

function updateViewport() {
  narrow.value = viewport.matches
  scheduleSelection()
}

function scheduleSelection() {
  cancelAnimationFrame(frame)
  frame = requestAnimationFrame(updateSelection)
}

function updateSelection() {
  const body = props.region?.querySelector('.article-markdown')
  const current = document.getSelection()
  if (drawerOpen.value || !body || !current?.rangeCount || current.isCollapsed) {
    if (document.activeElement !== selectionButton.value) selection.value = undefined
    return
  }
  const range = current.getRangeAt(0)
  const text = current.toString().trim()
  if (!text || !body.contains(range.startContainer) || !body.contains(range.endContainer)) {
    selection.value = undefined
    return
  }

  const headerBottom = document.querySelector('.site-header')?.getBoundingClientRect().bottom ?? 0
  const rect = Array.from(range.getClientRects()).reverse().find(rect =>
    rect.width > 0 && rect.bottom > headerBottom && rect.top < window.innerHeight
    && rect.right > 0 && rect.left < window.innerWidth
  )
  if (!rect) {
    selection.value = undefined
    return
  }
  const x = Math.max(54, Math.min((rect.left + rect.right) / 2, window.innerWidth - 54))
  const y = rect.bottom + 56 <= window.innerHeight ? rect.bottom + 12 : Math.max(headerBottom + 4, rect.top - 46)
  selection.value = { text, x, y }
}

onMounted(() => {
  viewport = window.matchMedia('(max-width: 760px)')
  viewport.addEventListener('change', updateViewport)
  document.addEventListener('selectionchange', scheduleSelection)
  window.addEventListener('scroll', scheduleSelection, true)
  window.addEventListener('resize', scheduleSelection)
  updateViewport()
})

onBeforeUnmount(() => {
  viewport?.removeEventListener('change', updateViewport)
  document.removeEventListener('selectionchange', scheduleSelection)
  window.removeEventListener('scroll', scheduleSelection, true)
  window.removeEventListener('resize', scheduleSelection)
  cancelAnimationFrame(frame)
  active.value?.controller.abort()
  active.value = undefined
})

function openDrawer() {
  drawerOpen.value = true
  selection.value = undefined
}

function askSelection() {
  if (!selection.value) return
  quote.value = selection.value.text
  validation.value = ''
  document.getSelection()?.removeAllRanges()
  openDrawer()
}

function closeDrawer() {
  stop()
  drawerOpen.value = false
}

function afterDrawerChange(open: boolean) {
  if (open) focusedInput.value?.focus({ preventScroll: true })
  else entry.value?.focus({ preventScroll: true })
}

function submit(value: string) {
  if (active.value) return
  validation.value = ''
  const text = value.trim()
  if (!text || Array.from(text).length > QUESTION_LIMIT) {
    validation.value = '请输入 1 到 1000 个字符的问题'
    return
  }
  if (quoteTooLong.value) return

  const input: ArticleQuestion = { question: text, ...(quote.value && { selectedText: quote.value }) }
  const turn = reactive<AssistantTurn>({ input, answer: '', status: 'streaming' })
  question.value = ''
  turns.value.push(turn)
  void generate(turn)
}

async function scrollToLatest() {
  await nextTick()
  const region = scrollRegion.value
  if (region) region.scrollTop = region.scrollHeight
}

async function generate(turn: AssistantTurn) {
  if (active.value) return
  const controller = new AbortController()
  active.value = { controller, turn }
  turn.answer = ''
  turn.error = undefined
  turn.needsLogin = false
  turn.status = 'streaming'
  void scrollToLatest()
  try {
    await askArticleAssistant(props.postId, turn.input, chunk => {
      if (controller.signal.aborted) return
      const region = scrollRegion.value
      const nearBottom = !region || region.scrollHeight - region.scrollTop - region.clientHeight < 48
      turn.answer += chunk
      if (nearBottom) void scrollToLatest()
    }, controller.signal)
    if (!controller.signal.aborted) turn.status = 'done'
  } catch (error) {
    if (controller.signal.aborted) return
    turn.status = 'error'
    turn.needsLogin = error instanceof ApiError && error.code === 40100
    turn.error = turn.needsLogin ? '登录已失效，请重新登录' :
      error instanceof Error ? error.message : '回答失败，请重试'
  } finally {
    if (active.value?.controller === controller) active.value = undefined
  }
}

function stop() {
  const request = active.value
  if (!request) return
  request.turn.status = 'stopped'
  active.value = undefined
  request.controller.abort()
}

function signIn() {
  userStore.clearUser()
  void router.push({ path: '/login', query: { redirect: route.fullPath } })
}

function handleQuestionKey(event: KeyboardEvent) {
  if (event.key !== 'Enter' || event.shiftKey || event.isComposing) return
  event.preventDefault()
  submit(question.value)
}
</script>

<template>
  <div class="article-assistant-entry">
    <button ref="entry" class="assistant-trigger" type="button" aria-haspopup="dialog" @click="openDrawer">
      <MessageOutlined aria-hidden="true" />
      <span>文章助手</span>
    </button>
  </div>

  <Teleport to="body">
    <button
      v-if="selection && !drawerOpen"
      ref="selectionButton"
      type="button"
      class="selection-action"
      :style="{ left: `${selection.x}px`, top: `${selection.y}px` }"
      @mousedown.prevent
      @click="askSelection"
      @keydown.esc="selection = undefined"
    >
      <MessageOutlined aria-hidden="true" />
      问 AI
    </button>
  </Teleport>

  <a-drawer
    :open="drawerOpen"
    title="文章助手"
    :placement="narrow ? 'bottom' : 'right'"
    :width="460"
    height="82dvh"
    :body-style="{ padding: 0, overflow: 'hidden' }"
    @close="closeDrawer"
    @after-open-change="afterDrawerChange"
  >
    <div class="assistant-panel">
      <div ref="scrollRegion" class="assistant-thread" aria-label="文章问答">
        <p v-if="title" class="assistant-article-title">{{ title }}</p>
        <p v-if="!turns.length" class="assistant-empty">可以询问整篇文章，也可以选中正文中的一段文字来提问。</p>
        <div v-for="(turn, index) in turns" :key="index" class="assistant-turn">
          <div class="assistant-question">
            <blockquote v-if="turn.input.selectedText" class="assistant-quote">{{ turn.input.selectedText }}</blockquote>
            <p>{{ turn.input.question }}</p>
          </div>
          <MarkdownContent v-if="turn.answer" :html="renderCommunityMarkdown(turn.answer).html" />
          <p v-if="turn.status === 'streaming' && !turn.answer" class="assistant-status" role="status">正在生成回答…</p>
          <p v-else-if="turn.status === 'stopped'" class="assistant-status" role="status">已停止生成</p>
          <div v-else-if="turn.status === 'error'" class="assistant-status">
            <p role="alert">{{ turn.error }}</p>
            <a-button v-if="turn.needsLogin" size="small" @click="signIn">重新登录</a-button>
            <a-button v-else size="small" :disabled="!!active" @click="generate(turn)">重试</a-button>
          </div>
        </div>
      </div>

      <form class="assistant-form" @submit.prevent="submit(question)">
        <div v-if="quote" class="assistant-citation">
          <blockquote class="assistant-quote">{{ quote }}</blockquote>
          <button type="button" class="remove-quote" aria-label="移除选中文字" @click="quote = ''">移除</button>
        </div>
        <p v-if="quoteTooLong" class="assistant-form-error" role="alert">选中文字超过 2000 字，请缩小选区。</p>
        <textarea
          ref="focusedInput"
          v-model="question"
          rows="3"
          aria-label="文章问题"
          placeholder="输入你想问的问题"
          @input="validation = ''"
          @keydown="handleQuestionKey"
        />
        <p v-if="validation" class="assistant-form-error" role="alert">{{ validation }}</p>
        <div class="assistant-controls">
          <a-button v-if="quote" :disabled="!!active || quoteTooLong" @click="submit(DEFAULT_QUESTION)">解释这段</a-button>
          <a-button v-if="active" class="assistant-send" @click="stop">停止生成</a-button>
          <a-button v-else class="assistant-send" type="primary" html-type="submit" :disabled="!question.trim() || quoteTooLong">
            发送
          </a-button>
        </div>
      </form>
    </div>
  </a-drawer>
</template>

<style scoped>
.article-assistant-entry {
  justify-self: end;
}

.assistant-trigger,
.selection-action {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 40px;
  padding: 0 14px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-md);
  background: var(--color-bg-white);
  color: var(--color-primary);
  font: inherit;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
}

.assistant-trigger:hover {
  border-color: var(--color-primary);
}

.selection-action {
  position: fixed;
  z-index: 110;
  transform: translateX(-50%);
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
  box-shadow: 0 4px 14px #171d4633;
}

.assistant-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  color: var(--color-text-primary);
}

.assistant-thread {
  min-height: 0;
  flex: 1;
  overflow: auto;
  padding: 20px 20px 8px;
  overflow-wrap: anywhere;
}

.assistant-article-title {
  margin: 0 0 16px;
  font-weight: 600;
}

.assistant-empty,
.assistant-status {
  color: var(--color-text-secondary);
}

.assistant-turn {
  display: grid;
  gap: 12px;
  margin-bottom: 22px;
}

.assistant-question {
  justify-self: end;
  max-width: 90%;
  padding: 10px 14px;
  border-radius: var(--radius-md);
  background: var(--color-bg-gray);
  white-space: pre-wrap;
}

.assistant-question p,
.assistant-status p {
  margin: 0;
}

.assistant-status p {
  margin-bottom: 6px;
}

.assistant-form {
  display: grid;
  gap: 10px;
  padding: 14px 20px max(18px, env(safe-area-inset-bottom));
  border-top: 1px solid var(--color-border-light);
}

.assistant-form textarea {
  width: 100%;
  padding: 9px 12px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-md);
  background: var(--color-bg-white);
  color: inherit;
  font: inherit;
  resize: none;
}

.assistant-form textarea:focus-visible {
  outline: 2px solid var(--color-primary);
  outline-offset: 1px;
}

.assistant-quote {
  display: -webkit-box;
  overflow: hidden;
  margin: 0;
  padding-inline-start: 9px;
  border-inline-start: 2px solid var(--color-primary);
  color: var(--color-text-secondary);
  font-size: 0.9em;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}

.assistant-question .assistant-quote {
  margin-bottom: 6px;
}

.assistant-citation {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}

.remove-quote {
  flex: none;
  border: 0;
  background: transparent;
  color: var(--color-primary);
  font: inherit;
  cursor: pointer;
}

.assistant-form-error {
  margin: 0;
  color: var(--color-error, #a5261d);
}

.assistant-controls {
  display: flex;
  gap: 8px;
}

.assistant-send {
  margin-inline-start: auto;
}
</style>
