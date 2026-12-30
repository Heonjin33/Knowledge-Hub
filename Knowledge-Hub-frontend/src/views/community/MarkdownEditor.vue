<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import {
  BoldOutlined, CodeOutlined, CommentOutlined, FontSizeOutlined, ItalicOutlined, LinkOutlined,
  LockOutlined, OrderedListOutlined, PictureOutlined, RedoOutlined, UndoOutlined, UnlockOutlined, UnorderedListOutlined,
} from '@ant-design/icons-vue'
import { defaultKeymap, history, historyKeymap, redo, undo } from '@codemirror/commands'
import { Compartment, EditorSelection, EditorState, Transaction } from '@codemirror/state'
import { drawSelection, EditorView, keymap, placeholder } from '@codemirror/view'
import { uploadCommunityImage } from '@/api'
import {
  IMAGE_ACCEPT, inspectCommunityImages, isCommunityImageUrl, MAX_ARTICLE_IMAGES, MAX_IMAGE_SIZE,
  renderCommunityMarkdown,
} from './communityMarkdown'
import MarkdownContent from './MarkdownContent.vue'
import { markdownSource } from './communitySourceEditor'

const props = defineProps<{ busy: boolean }>()
const source = defineModel<string>({ required: true })
const emit = defineEmits<{ uploadState: [blocked: boolean] }>()

type Layout = 'split' | 'editor' | 'preview'
type Pane = 'source' | 'preview'
type ImageUpload = { id: number; file: File; marker: string; state: 'uploading' | 'failed'; error: string }

const editorHost = ref<HTMLElement>()
const previewPane = ref<HTMLElement>()
const fileInput = ref<HTMLInputElement>()
const uploads = ref<ImageUpload[]>([])
const wide = ref(false)
const layout = ref<Layout>('editor')
const scrollLocked = ref(true)
const status = ref('')
const notice = ref('')
const editorAccess = new Compartment()
const programmaticScroll = new WeakMap<HTMLElement, number>()
let lastScrolled: Pane = 'source'
let editor: EditorView | undefined
let widthQuery: MediaQueryList | undefined
let alive = true
let nextUpload = 0

const layouts = computed<{ value: Layout; label: string }[]>(() => [
  { value: 'editor', label: '编辑' },
  ...(wide.value ? [{ value: 'split' as const, label: '分屏' }] : []),
  { value: 'preview', label: '预览' },
])
const inspect = computed(() => inspectCommunityImages(source.value))
const previewSource = computed(() => uploads.value.reduce(
  (text, upload) => text.replace(upload.marker, ''),
  source.value,
))
const previewHtml = computed(() => renderCommunityMarkdown(previewSource.value).html)
const blocked = computed(() => uploads.value.length > 0 || source.value.includes('⟦图片上传-'))

watch(blocked, value => emit('uploadState', value), { immediate: true, flush: 'sync' })
watch(source, value => {
  uploads.value = uploads.value.filter(upload => value.includes(upload.marker))
  if (editor && editor.state.doc.toString() !== value) {
    editor.dispatch({
      changes: { from: 0, to: editor.state.doc.length, insert: value },
      annotations: Transaction.addToHistory.of(false),
    })
  }
})
watch(() => props.busy, busy => {
  editor?.dispatch({ effects: editorAccess.reconfigure(editability(busy)) })
})
watch([layout, scrollLocked], () => {
  void nextTick(() => syncScroll(lastScrolled))
})

function editability(busy: boolean) {
  return [EditorView.editable.of(!busy), EditorState.readOnly.of(busy)]
}

function syncWidth() {
  wide.value = Boolean(widthQuery?.matches)
  if (!wide.value && layout.value === 'split') layout.value = 'editor'
}

onMounted(() => {
  widthQuery = window.matchMedia('(min-width: 900px)')
  syncWidth()
  if (wide.value) layout.value = 'split'
  widthQuery.addEventListener('change', syncWidth)

  if (!editorHost.value) return
  editor = new EditorView({
    parent: editorHost.value,
    doc: source.value,
    extensions: [
      markdownSource,
      history(),
      drawSelection(),
      keymap.of([...defaultKeymap, ...historyKeymap]),
      EditorView.lineWrapping,
      EditorView.contentAttributes.of({ id: 'article-body', 'aria-label': '文章正文', spellcheck: 'false' }),
      placeholder('在这里写 Markdown 正文'),
      editorAccess.of(editability(props.busy)),
      EditorView.updateListener.of(update => {
        if (update.docChanged) source.value = update.state.doc.toString()
      }),
      EditorView.domEventHandlers({
        paste(event) {
          const files = Array.from(event.clipboardData?.files ?? [])
          if (!files.length) return false
          addImages(files)
          return true
        },
        dragover(event) {
          return Boolean(event.dataTransfer?.types.includes('Files'))
        },
        drop(event, view) {
          const files = Array.from(event.dataTransfer?.files ?? [])
          if (!files.length) return false
          const at = view.posAtCoords({ x: event.clientX, y: event.clientY })
          if (at !== null) view.dispatch({ selection: { anchor: at } })
          addImages(files)
          return true
        },
      }),
    ],
  })
  editor.scrollDOM.addEventListener('scroll', onSourceScroll, { passive: true })
})

onBeforeUnmount(() => {
  alive = false
  widthQuery?.removeEventListener('change', syncWidth)
  editor?.scrollDOM.removeEventListener('scroll', onSourceScroll)
  editor?.destroy()
})

function syncScroll(pane: Pane) {
  if (layout.value !== 'split' || !scrollLocked.value || !editor || !previewPane.value) return
  const [origin, target] = pane === 'source'
    ? [editor.scrollDOM, previewPane.value]
    : [previewPane.value, editor.scrollDOM]
  const range = origin.scrollHeight - origin.clientHeight
  if (range <= 0) return
  const progress = Math.max(0, Math.min(1, origin.scrollTop / range))
  const top = progress * (target.scrollHeight - target.clientHeight)
  if (Math.abs(target.scrollTop - top) <= 1) return
  target.scrollTop = top
  programmaticScroll.set(target, target.scrollTop)
}

function onScroll(pane: Pane, element?: HTMLElement) {
  if (!element || layout.value !== 'split') return
  const expected = programmaticScroll.get(element)
  programmaticScroll.delete(element)
  // 忽略对侧同步后生成的 scroll 事件，避免两栏反馈回跳。
  if (expected !== undefined && Math.abs(element.scrollTop - expected) <= 1) return
  lastScrolled = pane
  syncScroll(pane)
}

function onSourceScroll() {
  onScroll('source', editor?.scrollDOM)
}

function currentSource() {
  return editor?.state.doc.toString() ?? source.value
}

function replaceText(from: number, to: number, insert: string, selection?: EditorSelection) {
  editor?.dispatch({
    changes: { from, to, insert },
    selection,
    scrollIntoView: Boolean(selection),
    userEvent: 'input',
  })
}

function wrapSelection(prefix: string, suffix: string, example: string) {
  if (!editor || props.busy) return
  const { doc, selection } = editor.state
  const { from, to } = selection.main
  const selectionText = doc.sliceString(from, to)
  const wrappedFrom = from - prefix.length
  const wrappedTo = to + suffix.length
  if (wrappedFrom >= 0 && wrappedTo <= doc.length && selectionText
      && doc.sliceString(wrappedFrom, from) === prefix && doc.sliceString(to, wrappedTo) === suffix) {
    replaceText(wrappedFrom, wrappedTo, selectionText, EditorSelection.single(wrappedFrom, wrappedFrom + selectionText.length))
  } else {
    const text = selectionText || example
    const start = from + prefix.length
    replaceText(from, to, prefix + text + suffix, EditorSelection.single(start, start + text.length))
  }
  editor.focus()
}

function formatLines(prefix: (line: number) => string, existing: RegExp, toggle = true) {
  if (!editor || props.busy) return
  const { doc, selection } = editor.state
  const { from, to, empty } = selection.main
  const start = doc.lineAt(from).from
  const end = doc.lineAt(empty ? to : to - 1).to
  const lines = doc.sliceString(start, end).split('\n')
  const remove = toggle && lines.every(line => existing.test(line))
  const text = lines.map((line, index) => (remove ? '' : prefix(index)) + line.replace(existing, '')).join('\n')
  const nextSelection = empty ? EditorSelection.single(start + text.length) : EditorSelection.single(start, start + text.length)
  replaceText(start, end, text, nextSelection)
  editor.focus()
}

function setHeading({ key }: { key: string | number }) {
  const level = Number(key)
  formatLines(() => level ? '#'.repeat(level) + ' ' : '', /^#{1,6}[ \t]+/, false)
}

function useHistory(command: typeof undo) {
  if (!editor || props.busy) return
  command(editor)
  editor.focus()
}

const toolbarActions = [
  { label: '加粗', icon: BoldOutlined, run: () => wrapSelection('**', '**', '加粗文字') },
  { label: '斜体', icon: ItalicOutlined, run: () => wrapSelection('*', '*', '斜体文字') },
  { label: '引用', icon: CommentOutlined, run: () => formatLines(() => '> ', /^> ?/) },
  { label: '无序列表', icon: UnorderedListOutlined, run: () => formatLines(() => '- ', /^[-+*][ \t]+/) },
  { label: '有序列表', icon: OrderedListOutlined, run: () => formatLines(index => (index + 1) + '. ', /^\d+[.)][ \t]+/) },
  { label: '代码块', icon: CodeOutlined, run: () => wrapSelection('\n```\n', '\n```\n', '代码') },
  { label: '行内代码', icon: CodeOutlined, run: () => wrapSelection('`', '`', '代码') },
  { label: '链接', icon: LinkOutlined, run: () => wrapSelection('[', '](https://)', '链接文字') },
  { label: '撤销', icon: UndoOutlined, run: () => useHistory(undo) },
  { label: '重做', icon: RedoOutlined, run: () => useHistory(redo) },
]

function imageMarkup(file: File, url: string) {
  const filename = file.name.replace(/\.[^.\s]+$/, '')
  const alt = filename.replace(/[\r\n]/g, ' ').replace(/[\\[\]]/g, '\\$&').trim() || '图片'
  return '![' + alt + '](' + url + ')'
}

async function uploadImage(upload: ImageUpload) {
  if (!currentSource().includes(upload.marker)) return
  upload.state = 'uploading'
  upload.error = ''
  try {
    if (upload.file.size === 0) throw new Error('图片文件为空')
    if (upload.file.size > MAX_IMAGE_SIZE) throw new Error('单张图片最大为 5 MiB')
    if (upload.file.type && !IMAGE_ACCEPT.split(',').includes(upload.file.type)) {
      throw new Error('请选择 JPEG、PNG 或 WebP 图片')
    }

    const result = await uploadCommunityImage(upload.file)
    if (!alive) return
    if (!isCommunityImageUrl(result.url)) throw new Error('服务器返回了无效的图片地址')
    const start = currentSource().indexOf(upload.marker)
    if (start >= 0) {
      replaceText(start, start + upload.marker.length, imageMarkup(upload.file, result.url))
      status.value = '已插入图片 ' + upload.file.name
    }
  } catch (error) {
    if (!alive || !currentSource().includes(upload.marker)) return
    upload.state = 'failed'
    upload.error = error instanceof Error ? error.message : '图片上传失败，请重试'
  }
}

function addImages(files: File[]) {
  if (props.busy || !editor || !files.length) return
  notice.value = ''
  const available = Math.max(0, MAX_ARTICLE_IMAGES - inspect.value.count - uploads.value.length)
  if (files.length > available) notice.value = '每篇文章最多插入 20 处图片引用'
  const additions = files.slice(0, available).map(file => {
    const id = ++nextUpload
    return reactive<ImageUpload>({ id, file, marker: '⟦图片上传-' + id + '⟧', state: 'uploading', error: '' })
  })
  if (!additions.length) return
  const { from, to } = editor.state.selection.main
  const insert = '\n' + additions.map(upload => upload.marker).join('\n') + '\n'
  uploads.value.push(...additions)
  replaceText(from, to, insert, EditorSelection.single(from + insert.length))
  for (const upload of additions) void uploadImage(upload)
}

function removeImage(upload: ImageUpload) {
  const start = currentSource().indexOf(upload.marker)
  if (start >= 0) replaceText(start, start + upload.marker.length, '')
}

function chooseFiles(event: Event) {
  const input = event.target as HTMLInputElement
  addImages(Array.from(input.files ?? []))
  input.value = ''
}

async function changeLayout(next: Layout) {
  layout.value = next
  if (next === 'editor') {
    await nextTick()
    editor?.focus()
  }
}

</script>

<template>
  <div class="article-editor">
    <header class="editor-controls">
      <div v-show="layout !== 'preview'" class="editor-tools" :inert="busy">
        <div class="formatting-tools" role="group" aria-label="Markdown 格式">
          <a-dropdown :trigger="['click']">
            <button type="button" aria-label="标题级别" title="标题级别"><FontSizeOutlined aria-hidden="true" /></button>
            <template #overlay>
              <a-menu :selectable="false" @click="setHeading">
                <a-menu-item key="0">正文</a-menu-item>
                <a-menu-item v-for="level in 6" :key="String(level)">标题 {{ level }}</a-menu-item>
              </a-menu>
            </template>
          </a-dropdown>
          <button v-for="action in toolbarActions" :key="action.label" type="button"
            :title="action.label" :aria-label="action.label" @click="action.run">
            <component :is="action.icon" aria-hidden="true" />
          </button>
        </div>
        <input ref="fileInput" type="file" :accept="IMAGE_ACCEPT" multiple hidden @change="chooseFiles" />
        <a-button class="community-button upload-button" @click="fileInput?.click()">
          <template #icon><PictureOutlined aria-hidden="true" /></template>
          插入图片
        </a-button>
      </div>
      <div class="view-buttons" role="group" aria-label="编辑器视图">
        <button v-if="layout === 'split'" type="button" class="scroll-lock"
          :aria-pressed="scrollLocked" :title="scrollLocked ? '解锁同步滚动' : '锁定同步滚动'"
          @click="scrollLocked = !scrollLocked">
          <LockOutlined v-if="scrollLocked" aria-hidden="true" />
          <UnlockOutlined v-else aria-hidden="true" />
          同步滚动
        </button>
        <button
          v-for="item in layouts"
          :key="item.value"
          type="button"
          :aria-pressed="layout === item.value"
          @click="changeLayout(item.value)"
        >
          {{ item.label }}
        </button>
      </div>
    </header>

    <div class="editor-panes" :class="{ 'editor-split': layout === 'split' }">
      <div
        v-show="layout !== 'preview'"
        class="editor-source"
        :inert="busy"
      >
        <div ref="editorHost" class="editor-mount"></div>
      </div>
      <section v-if="layout !== 'editor'" ref="previewPane" class="editor-preview" aria-label="文章预览"
        @scroll.passive="onScroll('preview', previewPane)">
        <MarkdownContent v-if="previewSource.trim()" class="preview-content" :html="previewHtml" />
        <p v-else class="editor-placeholder">正文预览</p>
      </section>
    </div>

    <p v-if="notice" class="upload-error" role="alert">{{ notice }}</p>
    <ul v-if="uploads.length" class="upload-list" aria-label="图片上传">
      <li v-for="upload in uploads" :key="upload.id" class="upload-row">
        <span class="upload-name">{{ upload.file.name }}</span>
        <span v-if="upload.state === 'uploading'" role="status">上传中…</span>
        <template v-else>
          <span class="upload-error" role="alert">{{ upload.error }}</span>
          <a-button size="small" type="link" @click="uploadImage(upload)">重试</a-button>
        </template>
        <a-button size="small" type="link" @click="removeImage(upload)">移除</a-button>
      </li>
    </ul>
    <span class="upload-status" role="status">{{ status }}</span>
  </div>
</template>

<style scoped>
.article-editor {
  position: relative;
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
  border: 0;
  border-radius: 0;
  font-family: var(--font-family);
}

.editor-controls {
  flex: none;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 12px;
  padding: 4px clamp(8px, 1.5vw, 24px);
  border-bottom: 1px solid var(--color-border-light);
  background: var(--color-bg-gray);
}

.editor-tools {
  display: flex;
  flex: 1 1 auto;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 8px;
  min-width: 0;
}

.formatting-tools {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px;
}

.formatting-tools button {
  display: inline-grid;
  width: 32px;
  height: 34px;
  place-items: center;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: 15px;
  cursor: pointer;
}

.formatting-tools button:hover { background: var(--color-accent-soft); color: var(--color-primary); }
.upload-button { flex: none; }
.view-buttons { display: flex; flex-wrap: wrap; gap: 4px; margin-inline-start: auto; }

.view-buttons button {
  min-height: 34px;
  padding-inline: 12px;
  border: 0;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text-secondary);
  font: inherit;
  cursor: pointer;
}

.view-buttons button[aria-pressed='true'],
.view-buttons button:hover {
  background: var(--color-accent-soft);
  color: var(--color-primary);
}

.view-buttons .scroll-lock { display: inline-flex; align-items: center; gap: 6px; }

.editor-panes {
  display: grid;
  flex: 1;
  grid-template-columns: minmax(0, 1fr);
  grid-template-rows: minmax(0, 1fr);
  min-width: 0;
  min-height: 0;
  overflow: hidden;
}

.editor-split { grid-template-columns: repeat(2, minmax(0, 1fr)); }

.editor-source {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
}

.editor-preview {
  min-width: 0;
  min-height: 0;
  overflow: auto;
  overscroll-behavior: contain;
  padding: clamp(12px, 2.5vw, 24px);
  background: var(--color-bg-white);
}

.preview-content { max-width: 880px; margin-inline: auto; }
.editor-split .editor-preview { border-inline-start: 1px solid var(--color-border-light); }

.editor-mount { flex: 1; min-height: 0; border: 0; border-radius: 0; }
.editor-mount :deep(.cm-editor) { height: 100%; min-width: 0; }
.editor-mount :deep(.cm-focused) { outline: none; }
.editor-mount :deep(.cm-scroller) {
  overflow: auto;
  overscroll-behavior: contain;
  font: 15px/1.7 "Cascadia Code", "SFMono-Regular", Consolas, var(--font-family), monospace;
}

.editor-mount :deep(.cm-content) {
  max-width: min(100%, 928px);
  margin-inline: auto;
  padding: clamp(12px, 2.5vw, 24px);
}

.editor-mount :deep(.cm-line) { padding: 0; }
.editor-mount :deep(.cm-md-mark) { color: #6c778a; }
.editor-mount :deep(.cm-md-list.cm-md-mark) { color: #8b4a28; font-weight: 650; }
.editor-mount :deep(.cm-md-heading) { color: #234bc5; font-weight: 650; }
.editor-mount :deep(.cm-md-quote) { color: #22734b; }
.editor-mount :deep(.cm-md-strong) { font-weight: 700; }
.editor-mount :deep(.cm-md-emphasis) { font-style: italic; }
.editor-mount :deep(.cm-md-strike) { text-decoration: line-through; }
.editor-mount :deep(.cm-md-link) { color: #3e56a1; }
.editor-mount :deep(.cm-md-url) { color: #674394; text-decoration: underline; }
.editor-mount :deep(.cm-md-code) { color: #a14a16; }
.editor-mount :deep(.cm-md-escape) { color: #745197; }
.editor-mount :deep(.cm-md-rule) { color: #687688; }

.editor-placeholder { padding: 14px; color: var(--color-text-light); }
.upload-list {
  flex: none;
  display: grid;
  gap: 4px;
  max-height: 110px;
  overflow: auto;
  padding: 4px 12px;
  margin: 0;
  list-style: none;
}

.upload-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 8px;
  color: var(--color-text-secondary);
  font-size: 13px;
}

.upload-name { color: var(--color-text-primary); overflow-wrap: anywhere; }
.upload-error { color: var(--color-error); font-size: 13px; }
.article-editor > .upload-error { padding-inline: 12px; }
.upload-status { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); }
</style>
