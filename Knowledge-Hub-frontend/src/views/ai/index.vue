<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import dayjs from 'dayjs'
import MarkdownIt from 'markdown-it'
import { message as antdMessage, Modal } from 'ant-design-vue'
import {
  CopyOutlined,
  DeleteOutlined,
  EditOutlined,
  LoadingOutlined,
  MessageOutlined,
  MoreOutlined,
  PlusOutlined,
  SendOutlined
} from '@ant-design/icons-vue'
import {
  addChatConversation,
  chatWithAiStream,
  deleteChatConversation,
  getChatConversationList,
  getChatHistoryByPage,
  renameChatConversation
} from '@/api'
import { useUserStore } from '@/stores'
import type { ChatMessage, LocalAiConversation } from '@/types'
import { getAvatarPlaceholder } from '@/utils/helpers'

interface UiMessage {
  id: string
  role: 'user' | 'ai'
  content: string
  createTime: string
  pending?: boolean
}

const PAGE_SIZE = 10
const STORAGE_KEY_PREFIX = 'knowledge-hub-ai-conversations'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const md = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true
})

const conversations = ref<LocalAiConversation[]>([])
const showHistory = ref(false)
const activeConversationId = ref<string | null>(null)
const messages = ref<UiMessage[]>([])
const inputValue = ref('')
const loadingHistory = ref(false)
const loadingMore = ref(false)
const sending = ref(false)
const renameModalOpen = ref(false)
const renameLoading = ref(false)
const renameConversationId = ref<string | null>(null)
const renameTitle = ref('')
const hasMore = ref(false)
const cursorCreateTime = ref<string | undefined>()
const messageListRef = ref<HTMLElement | null>(null)
const shouldAutoScroll = ref(true)

const activeConversation = computed(() =>
  conversations.value.find(item => item.id === activeConversationId.value)
)

const canSend = computed(() => inputValue.value.trim().length > 0 && !sending.value)

const storageKey = computed(() => {
  const userId = userStore.loginUser?.id
  return userId ? `${STORAGE_KEY_PREFIX}:${userId}` : STORAGE_KEY_PREFIX
})

onMounted(() => {
  localStorage.removeItem(STORAGE_KEY_PREFIX)
  conversations.value = readLocalConversations()
  syncRouteConversation()
  void loadConversationList()
})

watch(
  () => route.params.conversationId,
  () => {
    syncRouteConversation()
  }
)

function syncRouteConversation() {
  const rawId = route.params.conversationId
  const conversationId = Array.isArray(rawId) ? rawId[0] : rawId
  const nextId = conversationId || null

  if (nextId === activeConversationId.value) return

  activeConversationId.value = nextId
  messages.value = []
  cursorCreateTime.value = undefined
  hasMore.value = false
  shouldAutoScroll.value = true

  if (nextId) {
    void loadHistory(nextId, true)
  }
}

function readLocalConversations(): LocalAiConversation[] {
  try {
    const raw = localStorage.getItem(storageKey.value)
    if (!raw) return []
    const parsed = JSON.parse(raw) as LocalAiConversation[]
    if (!Array.isArray(parsed)) return []
    return parsed
      .filter(item => item?.id)
      .map(item => ({
        ...item,
        id: String(item.id)
      }))
  } catch {
    return []
  }
}

function saveLocalConversations() {
  localStorage.setItem(storageKey.value, JSON.stringify(conversations.value))
}

async function loadConversationList() {
  try {
    const response = await getChatConversationList()
    conversations.value = (response.data.data || []).map(item => ({
      id: String(item.id),
      title: item.title || '新聊天',
      updateTime: item.updateTime || item.createTime || new Date().toISOString()
    }))
    saveLocalConversations()
  } catch (error) {
    antdMessage.error(error instanceof Error ? error.message : '加载会话列表失败')
  }
}

function upsertConversation(conversation: LocalAiConversation) {
  const next = conversations.value.filter(item => item.id !== conversation.id)
  next.unshift(conversation)
  conversations.value = next
  saveLocalConversations()
}

function removeConversationLocal(conversationId: string) {
  conversations.value = conversations.value.filter(item => item.id !== conversationId)
  saveLocalConversations()
}

function updateConversationTitleLocal(conversationId: string, title: string) {
  conversations.value = conversations.value.map(item =>
    item.id === conversationId
      ? {
          ...item,
          title,
          updateTime: new Date().toISOString()
        }
      : item
  )
  saveLocalConversations()
}

function startNewChat() {
  if (sending.value) return
  showHistory.value = false
  router.push('/ai-assistant')
}

function selectConversation(conversationId: string) {
  if (sending.value) return
  showHistory.value = false
  if (conversationId === activeConversationId.value) return
  router.push(`/ai-assistant/${conversationId}`)
}

async function loadHistory(conversationId: string, reset: boolean) {
  const container = messageListRef.value
  const previousScrollHeight = container?.scrollHeight || 0
  const previousScrollTop = container?.scrollTop || 0

  if (reset) {
    loadingHistory.value = true
  } else {
    loadingMore.value = true
  }

  try {
    const response = await getChatHistoryByPage(
      conversationId,
      PAGE_SIZE,
      reset ? undefined : cursorCreateTime.value
    )
    const records = response.data.data.records || []
    const orderedMessages = records
      .slice()
      .sort((a, b) => dayjs(a.createTime).valueOf() - dayjs(b.createTime).valueOf())
      .map(toUiMessage)

    if (reset) {
      messages.value = orderedMessages
    } else {
      messages.value = [...orderedMessages, ...messages.value]
    }

    const oldest = records
      .slice()
      .sort((a, b) => dayjs(a.createTime).valueOf() - dayjs(b.createTime).valueOf())[0]
    cursorCreateTime.value = oldest?.createTime
      ? formatCursorTime(oldest.createTime)
      : cursorCreateTime.value
    hasMore.value = records.length === PAGE_SIZE

    await nextTick()
    if (reset) {
      scrollToBottomAfterRender()
    } else if (messageListRef.value) {
      messageListRef.value.scrollTop =
        messageListRef.value.scrollHeight - previousScrollHeight + previousScrollTop
    }
  } catch (error) {
    antdMessage.error(error instanceof Error ? error.message : '加载对话历史失败')
  } finally {
    loadingHistory.value = false
    loadingMore.value = false
  }
}

async function loadMoreHistory() {
  if (!activeConversationId.value || loadingMore.value || !hasMore.value) return
  await loadHistory(activeConversationId.value, false)
}

async function sendMessage() {
  const userMessage = inputValue.value.trim()
  if (!userMessage || sending.value) return

  clearComposer()
  sending.value = true
  let appendedToList = false

  const createdAt = new Date().toISOString()
  const userUiMessage: UiMessage = {
    id: `local-user-${Date.now()}`,
    role: 'user',
    content: userMessage,
    createTime: createdAt
  }
  const aiUiMessage: UiMessage = {
    id: `local-ai-${Date.now()}`,
    role: 'ai',
    content: '',
    createTime: createdAt,
    pending: true
  }

  try {
    const conversationId = await ensureConversation(userMessage)
    messages.value = [...messages.value, userUiMessage, aiUiMessage]
    appendedToList = true
    shouldAutoScroll.value = true
    await nextTick()
    scrollToBottom()

    await chatWithAiStream(
      {
        conversationId,
        userMessage
      },
      {
        onChunk: chunk => {
          aiUiMessage.content += chunk
          messages.value = [...messages.value]
          if (shouldAutoScroll.value) {
            void nextTick(scrollToBottom)
          }
        },
        onDone: () => {
          aiUiMessage.pending = false
          messages.value = [...messages.value]
        }
      }
    )

    aiUiMessage.pending = false
    upsertConversation({
      id: conversationId,
      title: activeConversation.value?.title || makeConversationTitle(userMessage),
      updateTime: new Date().toISOString()
    })

    if (route.path !== `/ai-assistant/${conversationId}`) {
      router.replace(`/ai-assistant/${conversationId}`)
    }
  } catch (error) {
    aiUiMessage.pending = false
    aiUiMessage.content = error instanceof Error ? error.message : 'AI 回复失败，请稍后重试'
    messages.value = appendedToList
      ? [...messages.value]
      : [...messages.value, userUiMessage, aiUiMessage]
    antdMessage.error(aiUiMessage.content)
  } finally {
    clearComposer()
    sending.value = false
  }
}

async function ensureConversation(initPrompt: string): Promise<string> {
  if (activeConversationId.value) {
    return activeConversationId.value
  }

  const response = await addChatConversation({ initPrompt })
  const conversationId = String(response.data.data)
  activeConversationId.value = conversationId
  const conversation = {
    id: conversationId,
    title: makeConversationTitle(initPrompt),
    updateTime: new Date().toISOString()
  }
  upsertConversation(conversation)
  return conversationId
}

function confirmDeleteConversation(conversation: LocalAiConversation) {
  Modal.confirm({
    title: '删除会话',
    content: `确定删除“${conversation.title}”吗？删除后该会话历史也会被清除。`,
    okText: '删除',
    okType: 'danger',
    cancelText: '取消',
    async onOk() {
      await deleteConversation(conversation.id)
    }
  })
}

function openRenameModal(conversation: LocalAiConversation) {
  renameConversationId.value = conversation.id
  renameTitle.value = conversation.title
  renameModalOpen.value = true
}

async function handleRenameConversation() {
  const conversationId = renameConversationId.value
  const title = renameTitle.value.trim()

  if (!conversationId) return
  if (!title) {
    antdMessage.warning('请输入会话名称')
    return
  }
  if (title.length > 50) {
    antdMessage.warning('会话名称不能超过50个字符')
    return
  }

  renameLoading.value = true
  try {
    await renameChatConversation({
      conversationId,
      title
    })
    updateConversationTitleLocal(conversationId, title)
    renameModalOpen.value = false
    antdMessage.success('会话已重命名')
  } catch (error) {
    antdMessage.error(error instanceof Error ? error.message : '重命名失败')
  } finally {
    renameLoading.value = false
  }
}

async function deleteConversation(conversationId: string) {
  try {
    await deleteChatConversation({ conversationId })
    removeConversationLocal(conversationId)

    if (activeConversationId.value === conversationId) {
      await router.push('/ai-assistant')
    }

    antdMessage.success('会话已删除')
  } catch (error) {
    antdMessage.error(error instanceof Error ? error.message : '删除会话失败')
  }
}

function toUiMessage(chatMessage: ChatMessage): UiMessage {
  const role = String(chatMessage.role).toLowerCase()
  return {
    id: String(chatMessage.id),
    role: role === 'ai' ? 'ai' : 'user',
    content: chatMessage.content || '',
    createTime: chatMessage.createTime
  }
}

function makeConversationTitle(content: string) {
  const normalized = content.replace(/\s+/g, ' ').trim()
  if (!normalized) return '新聊天'
  return normalized.length > 18 ? `${normalized.slice(0, 18)}...` : normalized
}

function formatCursorTime(value: string) {
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DDTHH:mm:ss') : value.replace(' ', 'T')
}

function renderMarkdown(content: string) {
  return md.render(content || '')
}

async function copyMessage(content: string) {
  if (!content) return

  try {
    await navigator.clipboard.writeText(content)
    antdMessage.success('已复制')
  } catch {
    antdMessage.error('复制失败')
  }
}

function formatMessageTime(value: string) {
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('HH:mm') : ''
}

function formatConversationTime(value: string) {
  const parsed = dayjs(value)
  if (!parsed.isValid()) return ''
  if (parsed.isSame(dayjs(), 'day')) return parsed.format('HH:mm')
  return parsed.format('MM-DD')
}

function scrollToBottom() {
  if (!messageListRef.value) return
  messageListRef.value.scrollTop = messageListRef.value.scrollHeight
}

function scrollToBottomAfterRender() {
  void nextTick(() => {
    scrollToBottom()
    requestAnimationFrame(scrollToBottom)
  })
}

function isNearBottom() {
  const container = messageListRef.value
  if (!container) return true
  return container.scrollHeight - container.scrollTop - container.clientHeight < 96
}

function handleMessageScroll() {
  shouldAutoScroll.value = isNearBottom()
}

function clearComposer() {
  inputValue.value = ''
}

function handleComposerKeydown(event: KeyboardEvent) {
  if (event.key !== 'Enter' || event.shiftKey) return
  event.preventDefault()
  void sendMessage()
}
</script>

<template>
  <div class="ai-page">
    <aside class="conversation-sidebar" aria-label="会话">
      <div class="sidebar-header">
        <h2 class="sidebar-title">会话记录</h2>
        <a-button type="primary" class="new-chat-button" @click="startNewChat">
          <template #icon>
            <PlusOutlined />
          </template>
          新建会话
        </a-button>
        <a-button
          class="history-toggle"
          :aria-expanded="showHistory"
          aria-controls="conversation-list"
          @click="showHistory = !showHistory"
        >
          {{ showHistory ? '收起记录' : '会话记录' }}
        </a-button>
      </div>

      <div id="conversation-list" class="conversation-list" :class="{ 'is-open': showHistory }">
        <div v-if="conversations.length === 0" class="empty-conversations">
          暂无历史会话
        </div>

        <div
          v-for="conversation in conversations"
          :key="conversation.id"
          class="conversation-item"
          :class="{ active: conversation.id === activeConversationId }"
        >
          <button
            type="button"
            class="conversation-select"
            :aria-current="conversation.id === activeConversationId ? 'true' : undefined"
            @click="selectConversation(conversation.id)"
          >
            <span class="conversation-title">{{ conversation.title }}</span>
            <span class="conversation-time">{{ formatConversationTime(conversation.updateTime) }}</span>
          </button>

          <a-dropdown :trigger="['click']">
            <button class="conversation-more" type="button" :aria-label="'更多操作：' + conversation.title" aria-haspopup="menu">
              <MoreOutlined />
            </button>
            <template #overlay>
              <a-menu>
                <a-menu-item key="rename" @click.stop="openRenameModal(conversation)">
                  <EditOutlined />
                  重命名
                </a-menu-item>
                <a-menu-item key="delete" danger @click.stop="confirmDeleteConversation(conversation)">
                  <DeleteOutlined />
                  删除会话
                </a-menu-item>
              </a-menu>
            </template>
          </a-dropdown>
        </div>
      </div>
    </aside>

    <section class="chat-panel">
      <header class="chat-header">
        <h1 class="chat-title">AI 助教</h1>
        <p class="chat-subtitle">{{ activeConversation?.title || '新会话' }}</p>
      </header>

      <div
        ref="messageListRef"
        class="message-list"
        :class="{ 'is-empty': messages.length === 0 && !loadingHistory && !hasMore }"
        @scroll="handleMessageScroll"
      >
        <div v-if="activeConversationId && hasMore" class="load-more-wrap">
          <a-button size="small" :loading="loadingMore" @click="loadMoreHistory">
            加载更多
          </a-button>
        </div>

        <a-spin :spinning="loadingHistory">
          <div v-if="messages.length === 0 && !loadingHistory" class="chat-empty">
            <div class="empty-logo">
              <MessageOutlined aria-hidden="true" />
            </div>
            <h2>从一个问题开始</h2>
            <p>输入一道题、一个概念，或一段需要梳理的学习资料。</p>
          </div>

          <div v-else class="message-stack">
            <div
              v-for="item in messages"
              :key="item.id"
              class="message-row"
              :class="{
                'message-row-user': item.role === 'user',
                'message-row-ai': item.role === 'ai'
              }"
            >
              <div class="message-avatar">
                <MessageOutlined v-if="item.role === 'ai'" aria-hidden="true" />
                <a-avatar
                  v-else
                  class="user-avatar-image"
                  :src="userStore.userAvatar || getAvatarPlaceholder(userStore.userNickname)"
                  :size="32"
                />
              </div>
              <div class="message-content-wrap">
                <div class="message-meta">
                  <span>{{ item.role === 'ai' ? 'AI 助教' : '我' }}</span>
                  <span>{{ formatMessageTime(item.createTime) }}</span>
                </div>
                <div class="message-bubble">
                  <div
                    v-if="item.role === 'ai'"
                    class="markdown-body"
                    v-html="renderMarkdown(item.content || (item.pending ? '思考中…' : ''))"
                  />
                  <p v-else>{{ item.content }}</p>
                  <LoadingOutlined v-if="item.pending" class="message-loading" />
                </div>
                <button
                  type="button"
                  class="copy-message-button"
                  :disabled="!item.content"
                  aria-label="复制消息"
                  @click.stop="copyMessage(item.content)"
                >
                  <CopyOutlined />
                  复制
                </button>
              </div>
            </div>
          </div>
        </a-spin>
      </div>

      <footer class="composer">
        <div class="composer-row">
          <a-textarea
            v-model:value="inputValue"
            class="composer-input"
            :auto-size="{ minRows: 1, maxRows: 5 }"
            placeholder="输入问题"
            aria-label="输入问题"
            aria-describedby="composer-hint"
            :disabled="sending"
            @keydown="handleComposerKeydown"
          />
          <a-button
            type="primary"
            size="large"
            :disabled="!canSend"
            :loading="sending"
            aria-label="发送消息"
            @click="sendMessage"
          >
            <template #icon>
              <SendOutlined aria-hidden="true" />
            </template>
          </a-button>
        </div>
        <p id="composer-hint" class="composer-hint"><kbd>Enter</kbd> 发送，<kbd>Shift + Enter</kbd> 换行</p>
      </footer>
    </section>
  </div>

  <a-modal
    v-model:open="renameModalOpen"
    title="重命名会话"
    ok-text="保存"
    cancel-text="取消"
    :confirm-loading="renameLoading"
    @ok="handleRenameConversation"
  >
    <a-input
      v-model:value="renameTitle"
      placeholder="请输入会话名称"
      :maxlength="50"
      show-count
      @pressEnter="handleRenameConversation"
    />
  </a-modal>
</template>

<style scoped>
.ai-page {
  display: grid;
  grid-template-columns: 252px minmax(0, 1fr);
  height: max(540px, calc(100dvh - var(--header-height) - 64px));
  overflow: hidden;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
  background: var(--color-bg-white);
}

.conversation-sidebar {
  display: flex;
  min-width: 0;
  min-height: 0;
  flex-direction: column;
  border-inline-end: 1px solid var(--color-border-light);
  background: #fafafc;
}

.sidebar-header {
  display: grid;
  gap: 12px;
  padding: 16px;
}

.sidebar-title {
  font-size: 14px;
  font-weight: 700;
}

.history-toggle {
  display: none;
}

.conversation-list {
  display: grid;
  align-content: start;
  gap: 4px;
  min-height: 0;
  padding: 0 12px 16px;
  overflow-y: auto;
  overscroll-behavior: contain;
}

.empty-conversations {
  padding: 12px 8px;
  color: var(--color-text-light);
  font-size: 13px;
}

.conversation-item {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  padding-inline-end: 4px;
  border-radius: var(--radius-md);
}

.conversation-item:hover,
.conversation-item:focus-within {
  background: var(--color-bg-gray);
}

.conversation-item.active {
  background: var(--color-accent-soft);
  color: var(--color-primary);
}

.conversation-select,
.conversation-more,
.copy-message-button {
  border: 0;
  border-radius: var(--radius-md);
  background: transparent;
  color: inherit;
  cursor: pointer;
  font: inherit;
}

.conversation-select {
  display: grid;
  min-width: 0;
  padding: 8px;
  text-align: start;
}

.conversation-title,
.chat-subtitle {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.conversation-title {
  font-size: 14px;
  font-weight: 600;
}

.conversation-time,
.chat-subtitle,
.message-meta,
.composer-hint {
  color: var(--color-text-light);
  font-size: 12px;
}

.conversation-more {
  display: grid;
  width: 32px;
  height: 36px;
  place-items: center;
  color: var(--color-text-secondary);
}

.conversation-more:hover,
.copy-message-button:hover:not(:disabled) {
  background: var(--color-accent-soft);
  color: var(--color-primary);
}

.chat-panel {
  display: grid;
  grid-template-rows: auto minmax(0, 1fr) auto;
  min-width: 0;
  min-height: 0;
}

.chat-header {
  min-width: 0;
  padding: 12px 24px;
  border-bottom: 1px solid var(--color-border-light);
}

.chat-title {
  font-size: 20px;
  font-weight: 700;
  line-height: 1.4;
}

.message-list {
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: 20px 24px;
}

.message-list.is-empty {
  display: grid;
  align-items: center;
}

.load-more-wrap {
  display: flex;
  justify-content: center;
  margin-bottom: 16px;
}

.chat-empty {
  display: grid;
  justify-items: center;
  gap: 8px;
  padding: 16px 0;
  color: var(--color-text-secondary);
  text-align: center;
}

.empty-logo,
.message-avatar {
  display: grid;
  place-items: center;
  background: var(--color-accent-soft);
  color: var(--color-primary);
}

.empty-logo {
  width: 48px;
  height: 48px;
  margin-bottom: 4px;
  border-radius: var(--radius-lg);
  font-size: 22px;
}

.chat-empty h2 {
  color: var(--color-text-primary);
  font-size: clamp(22px, 3vw, 28px);
  font-weight: 700;
}

.chat-empty p {
  max-width: 26em;
  font-size: 14px;
}

.message-stack,
.composer-row,
.composer-hint {
  max-width: 880px;
  margin-inline: auto;
}

.message-stack {
  display: grid;
  gap: 20px;
}

.message-row {
  display: flex;
  gap: 12px;
  align-items: flex-start;
  min-width: 0;
}

.message-row-user {
  flex-direction: row-reverse;
}

.message-avatar {
  flex: 0 0 32px;
  width: 32px;
  height: 32px;
  border-radius: var(--radius-md);
  font-size: 16px;
}

.message-row-user .message-avatar {
  background: transparent;
}

.message-content-wrap {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
  align-items: flex-start;
}

.message-row-user .message-content-wrap {
  align-items: flex-end;
}

.message-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 8px;
  margin-bottom: 4px;
}

.message-bubble {
  max-width: 100%;
  min-width: 0;
  padding: 12px 16px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
  background: var(--color-bg-gray);
  overflow-wrap: anywhere;
  line-height: 1.7;
}

.message-row-user .message-bubble {
  background: var(--color-accent-soft);
  border-color: transparent;
}

.message-row-user .message-bubble p {
  white-space: pre-wrap;
}

.message-loading {
  margin-inline-start: 8px;
  color: var(--color-primary);
}

.copy-message-button {
  display: inline-flex;
  min-height: 32px;
  align-items: center;
  gap: 4px;
  margin-top: 4px;
  padding-inline: 8px;
  color: var(--color-text-secondary);
  font-size: 12px;
}

.copy-message-button:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.composer {
  padding: 12px 24px;
  border-top: 1px solid var(--color-border-light);
}

.composer-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: end;
  gap: 8px;
}

.composer-input {
  min-height: 44px;
  padding: 8px 12px;
  resize: none;
}

.composer-hint {
  margin-top: 8px;
}

.composer-hint kbd {
  padding: 1px 4px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-sm);
  background: var(--color-bg-gray);
  color: inherit;
  font-size: 11px;
}

.markdown-body :deep(p),
.markdown-body :deep(ul),
.markdown-body :deep(ol),
.markdown-body :deep(pre),
.markdown-body :deep(blockquote),
.markdown-body :deep(table) {
  margin-bottom: 8px;
}

.markdown-body :deep(:last-child) {
  margin-bottom: 0;
}

.markdown-body :deep(ul),
.markdown-body :deep(ol) {
  padding-inline-start: 20px;
}

.markdown-body :deep(code) {
  padding: 2px 4px;
  border-radius: var(--radius-sm);
  background: var(--color-border-light);
  font-family: Consolas, Monaco, monospace;
  font-size: 0.9em;
}

.markdown-body :deep(pre) {
  overflow-x: auto;
  padding: 12px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-md);
  background: var(--color-bg-white);
  color: var(--color-text-primary);
}

.markdown-body :deep(pre code) {
  padding: 0;
  background: transparent;
  color: inherit;
}

.markdown-body :deep(table) {
  display: block;
  max-width: 100%;
  overflow-x: auto;
  border-collapse: collapse;
}

.markdown-body :deep(th),
.markdown-body :deep(td) {
  padding: 4px 8px;
  border: 1px solid var(--color-border);
  text-align: start;
}

.markdown-body :deep(blockquote) {
  padding-inline-start: 12px;
  border-inline-start: 2px solid var(--color-primary);
  color: var(--color-text-secondary);
}

@media (max-width: 760px) {
  .ai-page {
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: auto minmax(0, 1fr);
    height: max(440px, calc(100dvh - var(--header-height) - 40px));
  }

  .conversation-sidebar {
    border-inline-end: 0;
    border-bottom: 1px solid var(--color-border-light);
  }

  .sidebar-header {
    display: flex;
    justify-content: space-between;
    gap: 8px;
    padding: 8px 12px;
  }

  .sidebar-title,
  .conversation-list {
    display: none;
  }

  .history-toggle {
    display: inline-flex;
    align-items: center;
  }

  .conversation-list.is-open {
    display: grid;
    max-height: 176px;
    max-height: min(176px, 25dvh);
  }

  .chat-header,
  .message-list,
  .composer {
    padding-inline: 12px;
  }

  .message-row {
    gap: 8px;
  }

  .message-bubble {
    padding: 8px 12px;
  }
}
</style>
