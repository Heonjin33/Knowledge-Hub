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
  RobotOutlined,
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
  router.push('/ai-assistant')
}

function selectConversation(conversationId: string) {
  if (conversationId === activeConversationId.value || sending.value) return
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
    <aside class="conversation-sidebar">
      <div class="sidebar-header">
        <a-button block type="primary" class="new-chat-button" @click="startNewChat">
          <template #icon>
            <PlusOutlined />
          </template>
          新聊天
        </a-button>
      </div>

      <div class="conversation-list">
        <div v-if="conversations.length === 0" class="empty-conversations">
          <MessageOutlined />
          <span>暂无历史会话</span>
        </div>

        <button
          v-for="conversation in conversations"
          :key="conversation.id"
          type="button"
          class="conversation-item"
          :class="{ active: conversation.id === activeConversationId }"
          @click="selectConversation(conversation.id)"
        >
          <span class="conversation-title">{{ conversation.title }}</span>
          <span class="conversation-time">{{ formatConversationTime(conversation.updateTime) }}</span>

          <a-dropdown trigger="click">
            <button class="conversation-more" type="button" aria-label="更多会话操作" @click.stop>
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
        </button>
      </div>
    </aside>

    <section class="chat-panel">
      <header class="chat-header">
        <div class="chat-title-wrap">
          <div class="chat-logo">
            <RobotOutlined />
          </div>
          <div>
            <h1 class="chat-title">AI 助教</h1>
            <p class="chat-subtitle">
              {{ activeConversation?.title || '开启一个新的学习对话' }}
            </p>
          </div>
        </div>
      </header>

      <main ref="messageListRef" class="message-list" @scroll="handleMessageScroll">
        <div v-if="activeConversationId && hasMore" class="load-more-wrap">
          <a-button size="small" :loading="loadingMore" @click="loadMoreHistory">
            加载更多
          </a-button>
        </div>

        <a-spin :spinning="loadingHistory">
          <div v-if="messages.length === 0 && !loadingHistory" class="chat-empty">
            <div class="empty-logo">
              <RobotOutlined />
            </div>
            <h2>今天想学点什么？</h2>
            <p>向 AI 助教提问，它会回答你想知道的一切。</p>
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
                <RobotOutlined v-if="item.role === 'ai'" />
                <a-avatar
                  v-else
                  class="user-avatar-image"
                  :src="userStore.userAvatar || getAvatarPlaceholder(userStore.userNickname)"
                  :size="34"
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
                    v-html="renderMarkdown(item.content || (item.pending ? '思考中...' : ''))"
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
      </main>

      <footer class="composer">
        <a-textarea
          v-model:value="inputValue"
          class="composer-input"
          :auto-size="{ minRows: 1, maxRows: 5 }"
          placeholder="输入你的问题，Shift + Enter 换行"
          :disabled="sending"
          @keydown="handleComposerKeydown"
        />
        <a-button
          type="primary"
          shape="circle"
          size="large"
          class="send-button"
          :disabled="!canSend"
          :loading="sending"
          aria-label="发送消息"
          @click="sendMessage"
        >
          <template #icon>
            <SendOutlined />
          </template>
        </a-button>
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
  grid-template-columns: 280px minmax(0, 1fr);
  width: calc(100vw - 48px);
  height: calc(100vh - 112px);
  min-height: calc(100vh - 112px);
  margin-left: calc(50% - 50vw + 24px);
  background: var(--color-bg-white);
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
  overflow: hidden;
  box-shadow: var(--shadow-sm);
}

.conversation-sidebar {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
  height: 100%;
  overflow: hidden;
  background: var(--color-bg-gray);
  border-right: 1px solid var(--color-border-light);
}

.sidebar-header {
  padding: 16px;
}

.new-chat-button {
  height: 42px;
  border-radius: var(--radius-md) !important;
  box-shadow: var(--shadow-primary);
}

.conversation-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: 0 10px 16px;
}

.empty-conversations {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 48px 16px;
  color: var(--color-text-light);
  font-size: 14px;
}

.empty-conversations {
  line-height: 1.5;
}

.empty-conversations > span:first-child {
  font-size: 24px;
}

.conversation-item {
  position: relative;
  width: 100%;
  min-height: 46px;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 8px;
  padding: 10px 38px 10px 12px;
  border: 0;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text-primary);
  text-align: left;
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease;
}

.conversation-item:hover,
.conversation-item.active {
  background: var(--color-bg-white);
}

.conversation-item.active {
  color: var(--color-primary);
  box-shadow: inset 3px 0 0 var(--color-primary);
}

.conversation-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 14px;
  font-weight: 500;
}

.conversation-time {
  color: var(--color-text-light);
  font-size: 12px;
}

.conversation-more {
  position: absolute;
  right: 6px;
  top: 50%;
  width: 28px;
  height: 28px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
  opacity: 0;
  transform: translateY(-50%);
  transition: opacity 0.2s ease, background 0.2s ease;
}

.conversation-item:hover .conversation-more,
.conversation-more:hover {
  opacity: 1;
}

.conversation-more:hover {
  background: var(--color-border-light);
}

.chat-panel {
  display: grid;
  grid-template-rows: auto minmax(0, 1fr) auto;
  min-width: 0;
  min-height: 0;
  height: 100%;
  overflow: hidden;
  background: var(--color-bg-white);
}

.chat-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18px 24px;
  border-bottom: 1px solid var(--color-border-light);
}

.chat-title-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.chat-logo {
  width: 42px;
  height: 42px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: var(--radius-md);
  color: white;
  background: linear-gradient(135deg, var(--color-primary) 0%, var(--color-secondary) 100%);
  font-size: 22px;
}

.chat-title {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 20px;
  font-weight: 700;
  line-height: 1.3;
}

.chat-subtitle {
  max-width: 56vw;
  margin: 2px 0 0;
  color: var(--color-text-secondary);
  font-size: 13px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.message-list {
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: 18px 24px 24px;
  background: linear-gradient(180deg, #ffffff 0%, #fbfbfd 100%);
}

.load-more-wrap {
  display: flex;
  justify-content: center;
  margin-bottom: 16px;
}

.chat-empty {
  min-height: 460px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  color: var(--color-text-secondary);
}

.empty-logo {
  width: 72px;
  height: 72px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 18px;
  border-radius: 20px;
  color: var(--color-primary);
  background: rgba(117, 69, 230, 0.08);
  font-size: 34px;
}

.chat-empty h2 {
  margin-bottom: 8px;
  color: var(--color-text-primary);
  font-size: 28px;
  font-weight: 700;
}

.chat-empty p {
  max-width: 420px;
  margin: 0;
  font-size: 15px;
}

.message-stack {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.message-row {
  display: flex;
  gap: 12px;
  align-items: flex-start;
  width: 100%;
}

.message-row-user {
  flex-direction: row-reverse;
}

.message-avatar {
  flex: 0 0 auto;
  width: 34px;
  height: 34px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  color: white;
  background: var(--color-secondary);
  font-size: 16px;
}

.message-row-user .message-avatar {
  background: transparent;
}

.message-row-user .user-avatar-image {
  box-shadow: var(--shadow-sm);
}

.message-content-wrap {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  flex: 1;
  max-width: calc(100% - 46px);
  min-width: 0;
}

.message-row-user .message-content-wrap {
  align-items: flex-end;
}

.message-meta {
  display: flex;
  gap: 8px;
  margin-bottom: 6px;
  color: var(--color-text-light);
  font-size: 12px;
}

.message-bubble {
  position: relative;
  width: fit-content;
  max-width: min(100%, 1120px);
  padding: 12px 14px;
  border-radius: var(--radius-lg);
  color: var(--color-text-primary);
  background: var(--color-bg-gray);
  border: 1px solid var(--color-border-light);
  line-height: 1.7;
  word-break: break-word;
}

.message-row-user .message-bubble {
  max-width: min(100%, 980px);
  color: white;
  background: var(--color-primary);
  border-color: var(--color-primary);
}

.message-bubble p {
  margin: 0;
  white-space: pre-wrap;
}

.message-loading {
  margin-left: 8px;
  color: var(--color-primary);
}

.copy-message-button {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 28px;
  margin-top: 6px;
  padding: 4px 10px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-pill);
  background: var(--color-bg-white);
  color: var(--color-text-secondary);
  font-size: 12px;
  line-height: 1;
  cursor: pointer;
  box-shadow: var(--shadow-sm);
  opacity: 0;
  pointer-events: none;
  transition: opacity 0.2s ease, color 0.2s ease, border-color 0.2s ease;
}

.message-row:hover .copy-message-button,
.copy-message-button:focus-visible {
  opacity: 1;
  pointer-events: auto;
}

.copy-message-button:hover {
  color: var(--color-primary);
  border-color: var(--color-primary);
}

.copy-message-button:disabled {
  cursor: not-allowed;
  opacity: 0;
}

.composer {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: end;
  gap: 12px;
  padding: 18px 24px;
  border-top: 1px solid var(--color-border-light);
  background: var(--color-bg-white);
}

.composer-input :deep(textarea) {
  padding: 12px 14px;
  line-height: 1.6;
  resize: none;
}

.send-button {
  width: 46px;
  height: 46px;
  box-shadow: var(--shadow-primary);
}

.markdown-body :deep(p),
.markdown-body :deep(ul),
.markdown-body :deep(ol),
.markdown-body :deep(pre),
.markdown-body :deep(blockquote),
.markdown-body :deep(table) {
  margin-bottom: 10px;
}

.markdown-body :deep(p:last-child),
.markdown-body :deep(ul:last-child),
.markdown-body :deep(ol:last-child),
.markdown-body :deep(pre:last-child),
.markdown-body :deep(blockquote:last-child) {
  margin-bottom: 0;
}

.markdown-body :deep(ul),
.markdown-body :deep(ol) {
  padding-left: 20px;
}

.markdown-body :deep(code) {
  padding: 2px 5px;
  border-radius: var(--radius-sm);
  background: rgba(9, 11, 14, 0.08);
  font-family: Consolas, Monaco, monospace;
  font-size: 0.9em;
}

.markdown-body :deep(pre) {
  overflow-x: auto;
  padding: 12px;
  border-radius: var(--radius-md);
  background: #111827;
  color: #f9fafb;
}

.markdown-body :deep(pre code) {
  padding: 0;
  background: transparent;
  color: inherit;
}

.markdown-body :deep(a) {
  color: var(--color-secondary);
}

.markdown-body :deep(blockquote) {
  padding-left: 12px;
  border-left: 3px solid var(--color-primary);
  color: var(--color-text-secondary);
}

@media (max-width: 900px) {
  .ai-page {
    grid-template-columns: 1fr;
    width: 100%;
    min-height: calc(100vh - 96px);
    margin-left: 0;
  }

  .conversation-sidebar {
    border-right: 0;
    border-bottom: 1px solid var(--color-border-light);
  }

  .conversation-list {
    display: flex;
    gap: 8px;
    overflow-x: auto;
    padding: 0 16px 12px;
  }

  .conversation-item {
    min-width: 220px;
  }

  .message-content-wrap {
    max-width: 82%;
  }
}

@media (max-width: 640px) {
  .ai-page {
    border-radius: var(--radius-md);
  }

  .chat-header,
  .message-list,
  .composer {
    padding-left: 16px;
    padding-right: 16px;
  }

  .chat-empty {
    min-height: 360px;
  }

  .chat-empty h2 {
    font-size: 24px;
  }

  .message-content-wrap {
    max-width: 86%;
  }
}
</style>
