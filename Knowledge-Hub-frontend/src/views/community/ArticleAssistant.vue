<script setup lang="ts">
import { CloseOutlined, MessageOutlined } from '@ant-design/icons-vue'
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, shallowRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { askArticleAssistant, type ArticleQuestion } from '@/api/articleAssistant'
import { useUserStore } from '@/stores/user'
import { ApiError } from '@/utils/request'
import ArticleAssistantOrb from './ArticleAssistantOrb.vue'
import MarkdownContent from './MarkdownContent.vue'
import { renderCommunityMarkdown } from './communityMarkdown'

const props = defineProps<{ postId: string; title?: string; region?: HTMLElement; scrollContainer?: HTMLElement }>()
const open = defineModel<boolean>('open', { required: true })
const panelId = computed(() => `article-assistant-${props.postId}`)
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

interface AssistantTurn {
  id: string
  input: ArticleQuestion
  answer: string
  status: 'streaming' | 'done' | 'stopped' | 'error'
  error?: string
  needsLogin?: boolean
}

const QUESTION_LIMIT = 1_000
const SELECTION_LIMIT = 2_000
const DEFAULT_QUESTION = '请结合文章解释这段文字。'
const entry = ref<HTMLButtonElement>()
const panelHeading = ref<HTMLElement>()
const selectionButton = ref<HTMLButtonElement>()
const selection = ref<{ text: string; x: number; y: number }>()
const focusedInput = ref<HTMLTextAreaElement>()
const scrollRegion = ref<HTMLElement>()
const question = ref('')
const quote = ref('')
const validation = ref('')
const turns = ref<AssistantTurn[]>([])
const conversationId = ref<string>()
const active = shallowRef<{ controller: AbortController; turn: AssistantTurn }>()
const quoteTooLong = computed(() => Array.from(quote.value).length > SELECTION_LIMIT)
let frame = 0

function scheduleSelection() {
  cancelAnimationFrame(frame)
  frame = requestAnimationFrame(updateSelection)
}

function updateSelection() {
  const body = props.region?.querySelector('.article-markdown')
  const current = document.getSelection()
  if (!body || !current?.rangeCount || current.isCollapsed) {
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
  const bounds = props.scrollContainer?.getBoundingClientRect()
  const top = Math.max(headerBottom, bounds?.top ?? 0)
  const bottom = Math.min(window.innerHeight, bounds?.bottom ?? window.innerHeight)
  const left = Math.max(0, bounds?.left ?? 0)
  const right = Math.min(window.innerWidth, bounds?.right ?? window.innerWidth)
  const rect = Array.from(range.getClientRects()).reverse().find(rect =>
    rect.width > 0 && rect.bottom > top && rect.top < bottom && rect.right > left && rect.left < right
  )
  if (!rect) {
    selection.value = undefined
    return
  }
  const x = Math.max(left + 54, Math.min((rect.left + rect.right) / 2, right - 54))
  const y = rect.bottom + 56 <= bottom ? rect.bottom + 12 : Math.max(top + 4, rect.top - 46)
  selection.value = { text, x, y }
}

onMounted(() => {
  document.addEventListener('selectionchange', scheduleSelection)
  window.addEventListener('scroll', scheduleSelection, true)
  window.addEventListener('resize', scheduleSelection)
  scheduleSelection()
})

onBeforeUnmount(() => {
  document.removeEventListener('selectionchange', scheduleSelection)
  window.removeEventListener('scroll', scheduleSelection, true)
  window.removeEventListener('resize', scheduleSelection)
  cancelAnimationFrame(frame)
  active.value?.controller.abort()
  active.value = undefined
})

watch(open, opened => {
  if (opened) panelHeading.value?.focus({ preventScroll: true })
  else entry.value?.focus({ preventScroll: true })
  scheduleSelection()
}, { flush: 'post' })

function openAssistant() {
  open.value = true
  selection.value = undefined
}

async function askSelection() {
  if (!selection.value) return
  quote.value = selection.value.text
  validation.value = ''
  document.getSelection()?.removeAllRanges()
  openAssistant()
  await nextTick()
  focusedInput.value?.focus({ preventScroll: true })
}

function closeAssistant() {
  stop()
  open.value = false
}

function createTurnId() {
  // getRandomValues also works for an HTTP development server on the local network.
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  bytes[6] = (bytes[6] & 0x0f) | 0x40
  bytes[8] = (bytes[8] & 0x3f) | 0x80
  const hex = Array.from(bytes, byte => byte.toString(16).padStart(2, '0')).join('')
  return [hex.slice(0, 8), hex.slice(8, 12), hex.slice(12, 16), hex.slice(16, 20), hex.slice(20)].join('-')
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
  const turn = reactive<AssistantTurn>({ id: createTurnId(), input, answer: '', status: 'streaming' })
  question.value = ''
  quote.value = ''
  turns.value.push(turn)
  void generate(turn)
}

function retry(turn: AssistantTurn) {
  if (active.value) return
  const position = turns.value.indexOf(turn)
  if (position !== turns.value.length - 1) {
    // A retried question follows the completed turns that the model now remembers.
    turns.value.splice(position, 1)
    turns.value.push(turn)
  }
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
    await askArticleAssistant(props.postId, {
      ...turn.input,
      turnId: turn.id,
      articleConversationId: conversationId.value
    }, {
      onSession: id => {
        if (!controller.signal.aborted) conversationId.value = id
      },
      onChunk: chunk => {
        if (controller.signal.aborted) return
        const region = scrollRegion.value
        const nearBottom = !region || region.scrollHeight - region.scrollTop - region.clientHeight < 48
        turn.answer += chunk
        if (nearBottom) void scrollToLatest()
      }
    }, controller.signal)
    if (!controller.signal.aborted) turn.status = 'done'
  } catch (error) {
    if (controller.signal.aborted) return
    turn.status = 'error'
    turn.needsLogin = error instanceof ApiError && error.code === 40100
    if (error instanceof ApiError && error.code === 40430) {
      conversationId.value = undefined
      turn.error = '文章会话已过期，重试将开启新会话'
    } else {
      turn.error = turn.needsLogin ? '登录已失效，请重新登录' :
        error instanceof Error ? error.message : '回答失败，请重试'
    }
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
  <Teleport to="body">
    <button
      v-show="!open"
      ref="entry"
      class="assistant-trigger"
      type="button"
      title="打开文章助手"
      aria-label="打开文章助手"
      :aria-expanded="open"
      :aria-controls="panelId"
      @click="openAssistant"
    >
      <ArticleAssistantOrb />
    </button>
    <button
      v-if="selection"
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

  <aside
    v-show="open"
    :id="panelId"
    class="assistant-panel"
    :aria-labelledby="`${panelId}-heading`"
    @keydown.esc.stop="closeAssistant"
  >
    <header class="assistant-header">
      <div class="assistant-heading">
        <h2 :id="`${panelId}-heading`" ref="panelHeading" tabindex="-1">文章助手</h2>
        <p v-if="title" :title="title">{{ title }}</p>
      </div>
      <button class="assistant-close" type="button" aria-label="关闭文章助手" @click="closeAssistant">
        <CloseOutlined aria-hidden="true" />
      </button>
    </header>
    <div ref="scrollRegion" class="assistant-thread" role="region" aria-label="文章问答" tabindex="0">
      <div v-if="!turns.length" class="assistant-welcome">
        <ArticleAssistantOrb class="assistant-welcome-orb" />
        <p>可以直接询问整篇文章，也可以在正文中划词提问。</p>
      </div>
      <div v-for="turn in turns" :key="turn.id" class="assistant-turn">
        <div class="assistant-question">
          <blockquote v-if="turn.input.selectedText" class="assistant-quote">{{ turn.input.selectedText }}</blockquote>
          <p>{{ turn.input.question }}</p>
        </div>
        <MarkdownContent v-if="turn.answer" :html="renderCommunityMarkdown(turn.answer).html" />
        <p v-if="turn.status === 'streaming' && !turn.answer" class="assistant-status" role="status">正在生成回答…</p>
        <div v-else-if="turn.status === 'error' || turn.status === 'stopped'" class="assistant-status">
          <p :role="turn.status === 'error' ? 'alert' : 'status'">{{ turn.error || '已停止生成' }}</p>
          <a-button v-if="turn.needsLogin" size="small" @click="signIn">重新登录</a-button>
          <a-button v-else size="small" :disabled="!!active" @click="retry(turn)">重试</a-button>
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
        placeholder="输入关于这篇文章的问题"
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
  </aside>
</template>

<style scoped>
.assistant-trigger {
  position: fixed;
  z-index: 105;
  inset-inline-end: max(20px, env(safe-area-inset-right));
  inset-block-end: max(18px, env(safe-area-inset-bottom));
  display: grid;
  min-width: 68px;
  min-height: 72px;
  place-items: center;
  padding: 6px;
  border: 0;
  border-radius: 24px;
  background: transparent;
  cursor: pointer;
}

.assistant-trigger > .assistant-orb {
  transition: transform var(--ease-ui);
}

.assistant-trigger:is(:hover, :focus-visible) > .assistant-orb {
  transform: translateY(-3px);
}

.selection-action {
  position: fixed;
  z-index: 110;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 40px;
  padding: 0 14px;
  border: 1px solid var(--color-primary);
  border-radius: var(--radius-md);
  background: var(--color-primary);
  color: #fff;
  font: inherit;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
  transform: translateX(-50%);
  box-shadow: 0 4px 14px #171d4633;
}

.assistant-panel {
  display: grid;
  grid-template-rows: auto minmax(0, 1fr) auto;
  min-width: 0;
  min-height: 0;
  overflow: hidden;
  overscroll-behavior: contain;
  border-inline-start: 1px solid var(--color-border-light);
  background: var(--color-bg-white);
  color: var(--color-text-primary);
}

.assistant-header {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 16px 18px 14px 22px;
  border-bottom: 1px solid var(--color-border-light);
}

.assistant-heading {
  flex: 1;
  min-width: 0;
}

.assistant-heading h2 {
  font-size: 18px;
}

.assistant-heading p {
  overflow: hidden;
  color: var(--color-text-secondary);
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.assistant-close {
  display: grid;
  min-width: 36px;
  min-height: 36px;
  place-items: center;
  border: 0;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
}

.assistant-close:hover {
  background: var(--color-bg-gray);
  color: var(--color-primary);
}

.assistant-thread {
  min-width: 0;
  min-height: 0;
  overflow: auto;
  overscroll-behavior: contain;
  padding: 20px 22px 8px;
  overflow-wrap: anywhere;
}

.assistant-thread:focus-visible {
  outline-offset: -3px;
}

.assistant-welcome {
  display: grid;
  justify-items: start;
  gap: 10px;
  padding-block: 10px;
}

.assistant-welcome-orb {
  --orb-size: 62px;
}

.assistant-welcome,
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

@media (max-width: 840px) {
  .assistant-panel {
    border-inline-start: 0;
    border-block-start: 1px solid var(--color-border);
  }

  .assistant-header {
    padding: 8px 12px 8px 16px;
  }

  .assistant-thread {
    padding: 12px 16px 4px;
  }

  .assistant-welcome {
    grid-template-columns: auto 1fr;
    align-items: center;
    padding: 0;
    font-size: 14px;
  }

  .assistant-welcome-orb {
    --orb-size: 32px;
  }

  .assistant-form {
    padding: 10px 16px max(10px, env(safe-area-inset-bottom));
  }
}

@media (prefers-reduced-motion: reduce) {
  .assistant-trigger:is(:hover, :focus-visible) > .assistant-orb {
    transform: none;
  }
}
</style>
