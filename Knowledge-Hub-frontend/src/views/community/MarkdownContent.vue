<script setup lang="ts">
import { computed } from 'vue'
import { renderCommunityMarkdown } from './communityMarkdown'

const props = defineProps<{ source: string }>()
const html = computed(() => renderCommunityMarkdown(props.source))
</script>

<template>
  <div class="article-markdown" v-html="html"></div>
</template>

<style scoped>
.article-markdown {
  min-width: 0;
  color: var(--color-text-primary);
  line-height: 1.75;
  overflow-wrap: anywhere;
}

.article-markdown :deep(h1),
.article-markdown :deep(h2),
.article-markdown :deep(h3),
.article-markdown :deep(h4),
.article-markdown :deep(h5),
.article-markdown :deep(h6) {
  margin-block: 1.4em 0.55em;
  font-weight: 650;
  line-height: 1.35;
  scroll-margin-top: calc(var(--header-height) + 18px);
}

.article-markdown :deep(h1) { font-size: 1.6em; }
.article-markdown :deep(h2) { font-size: 1.35em; }
.article-markdown :deep(h3) { font-size: 1.18em; }

.article-markdown :deep(p),
.article-markdown :deep(ul),
.article-markdown :deep(ol),
.article-markdown :deep(pre),
.article-markdown :deep(blockquote),
.article-markdown :deep(.markdown-table-scroll) {
  margin-block: 0.8em;
}

.article-markdown :deep(ul),
.article-markdown :deep(ol) {
  padding-inline-start: 1.6em;
}

.article-markdown :deep(blockquote) {
  padding: 0.25em 1em;
  border-inline-start: 3px solid var(--color-primary);
  background: var(--color-bg-gray);
  color: var(--color-text-secondary);
}

.article-markdown :deep(pre) {
  max-width: 100%;
  padding: clamp(14px, 2vw, 24px);
  overflow: auto;
  border-radius: var(--radius-md);
  background: #f3f6f9;
  color: #1f2733;
  tab-size: 4;
}

.article-markdown :deep(code) {
  padding: 0.1em 0.3em;
  border-radius: 4px;
  background: var(--color-bg-gray);
  font-family: "Cascadia Code", "SFMono-Regular", Consolas, "Liberation Mono", ui-monospace, monospace;
  font-size: 0.9em;
}

.article-markdown :deep(pre code) {
  padding: 0;
  background: transparent;
  white-space: pre;
}

.article-markdown :deep(.hljs-keyword),
.article-markdown :deep(.hljs-selector-tag),
.article-markdown :deep(.hljs-built_in) { color: #2444d8; }
.article-markdown :deep(.hljs-type),
.article-markdown :deep(.hljs-title),
.article-markdown :deep(.hljs-attr) { color: #a22938; }
.article-markdown :deep(.hljs-string),
.article-markdown :deep(.hljs-regexp),
.article-markdown :deep(.hljs-addition) { color: #1b6a43; }
.article-markdown :deep(.hljs-number),
.article-markdown :deep(.hljs-literal),
.article-markdown :deep(.hljs-symbol) { color: #985111; }
.article-markdown :deep(.hljs-comment),
.article-markdown :deep(.hljs-quote) { color: #5c687a; font-style: italic; }
.article-markdown :deep(.hljs-meta) { color: #71439a; }
.article-markdown :deep(img) { max-width: 100%; height: auto; vertical-align: middle; }

.article-markdown :deep(.markdown-table-scroll) {
  width: fit-content;
  max-width: 100%;
  overflow: auto;
}

.article-markdown :deep(table) {
  border-collapse: collapse;
}

.article-markdown :deep(th),
.article-markdown :deep(td) {
  min-width: 5ch;
  padding: 8px 14px;
  border: 1px solid #d3dce6;
}

.article-markdown :deep(th) { background: #f8fafc; }
.article-markdown :deep(tbody tr:nth-child(even)) { background: #f3f6f9; }
.article-markdown :deep(a) { text-decoration: underline; }
.article-markdown > :deep(:first-child) { margin-block-start: 0; }
.article-markdown > :deep(:last-child) { margin-block-end: 0; }
</style>
