<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { MarkdownHeading } from './communityMarkdown'

const props = defineProps<{ headings: MarkdownHeading[]; region: HTMLElement; scrollContainer?: HTMLElement }>()
const list = ref<HTMLUListElement>()
const activeId = ref(props.headings[0]?.id)
const firstLevel = computed(() => Math.min(...props.headings.map(heading => heading.level)))
let sections: HTMLElement[] = []
let clickedSection: HTMLElement | undefined
let pendingFrame = 0
let observer: ResizeObserver | undefined

function updateActiveSection() {
  pendingFrame = 0
  const first = sections[0]
  if (!first) return
  const bounds = props.scrollContainer?.getBoundingClientRect()
  const readingLine = (bounds?.top ?? 0) + Number.parseFloat(getComputedStyle(first).scrollMarginTop) + 2
  const readingBottom = bounds?.bottom ?? window.innerHeight
  const page = props.scrollContainer ?? document.scrollingElement
  const atEnd = page && page.scrollHeight - page.clientHeight - page.scrollTop <= 2

  // 页底空间不足时，浏览器可能无法把点击的标题滚到导航栏下方。
  if (clickedSection && atEnd) {
    const top = clickedSection.getBoundingClientRect().top
    if (top >= readingLine - 3 && top < readingBottom) return
  }
  clickedSection = undefined

  if (atEnd && page.scrollTop > 0) {
    const last = sections[sections.length - 1]
    if (last.getBoundingClientRect().top < readingBottom) {
      activeId.value = last.id
      return
    }
  }

  for (let index = sections.length - 1; index > 0; index--) {
    if (sections[index].getBoundingClientRect().top <= readingLine) {
      activeId.value = sections[index].id
      return
    }
  }
  activeId.value = first.id
}

function scheduleUpdate() {
  if (!pendingFrame) pendingFrame = window.requestAnimationFrame(updateActiveSection)
}

function selectLinkedSection() {
  const section = sections.find(item => '#' + encodeURIComponent(item.id) === window.location.hash)
  if (section) activeId.value = section.id
  clickedSection = section
  scheduleUpdate()
  return section
}

function revealSection(section: HTMLElement) {
  section.focus({ preventScroll: true })
  section.scrollIntoView({ block: 'start' })
}

function followLink(event: MouseEvent, id: string) {
  if (event.metaKey || event.ctrlKey || event.altKey || event.shiftKey) return
  const section = sections.find(item => item.id === id)
  if (!section) return

  clickedSection = section
  activeId.value = id
  // 标题与站点元素同名时，使用正文范围内的标题。
  if (document.getElementById(id) !== section) {
    event.preventDefault()
    revealSection(section)
  }
  scheduleUpdate()
}

watch(activeId, () => {
  const menu = list.value
  const link = menu?.querySelector('[aria-current="location"]')
  if (!menu || !link) return
  const item = link.getBoundingClientRect()
  const bounds = menu.getBoundingClientRect()
  if (item.top < bounds.top) menu.scrollTop += item.top - bounds.top
  else if (item.bottom > bounds.bottom) menu.scrollTop += item.bottom - bounds.bottom
}, { flush: 'post' })

watch(() => props.scrollContainer, (container, previous) => {
  previous?.removeEventListener('scroll', scheduleUpdate)
  container?.addEventListener('scroll', scheduleUpdate, { passive: true })
  scheduleUpdate()
}, { flush: 'post' })

onMounted(() => {
  const content = props.region.querySelector('.article-markdown')
  if (!content) return
  sections = Array.from(content.querySelectorAll<HTMLElement>('h1[id], h2[id], h3[id], h4[id], h5[id], h6[id]'))
  // 详情加载完成后恢复链接里的章节位置。
  const target = selectLinkedSection()
  if (target) revealSection(target)

  window.addEventListener('scroll', scheduleUpdate, { passive: true })
  props.scrollContainer?.addEventListener('scroll', scheduleUpdate, { passive: true })
  window.addEventListener('resize', scheduleUpdate)
  window.addEventListener('hashchange', selectLinkedSection)
  observer = new ResizeObserver(scheduleUpdate)
  observer.observe(content)
  scheduleUpdate()
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', scheduleUpdate)
  props.scrollContainer?.removeEventListener('scroll', scheduleUpdate)
  window.removeEventListener('resize', scheduleUpdate)
  window.removeEventListener('hashchange', selectLinkedSection)
  window.cancelAnimationFrame(pendingFrame)
  observer?.disconnect()
})
</script>

<template>
  <nav class="article-outline" aria-label="文章目录">
    <p class="outline-title">目录</p>
    <ul ref="list" class="outline-list">
      <li v-for="heading in headings" :key="heading.id">
        <a
          :href="'#' + encodeURIComponent(heading.id)"
          :aria-current="activeId === heading.id ? 'location' : undefined"
          :style="{ '--outline-depth': heading.level - firstLevel }"
          @click="followLink($event, heading.id)"
        >{{ heading.text }}</a>
      </li>
    </ul>
  </nav>
</template>

<style scoped>
.article-outline {
  position: sticky;
  top: var(--article-heading-offset, calc(var(--header-height) + 18px));
  display: grid;
  grid-template-rows: auto minmax(0, 1fr);
  min-width: 0;
  max-height: var(--article-outline-height, calc(100dvh - var(--header-height) - 36px));
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
  background: var(--color-bg-white);
}

.outline-title {
  padding: 14px 16px;
  border-bottom: 1px solid var(--color-border-light);
  font-size: 16px;
  font-weight: 700;
}

.outline-list {
  display: grid;
  gap: 2px;
  overflow: auto;
  margin: 0;
  padding: 6px 4px 10px;
  list-style: none;
}

.outline-list a {
  display: block;
  padding-block: 6px;
  padding-inline: calc(10px + 12px * var(--outline-depth)) 10px;
  border-inline-start: 3px solid transparent;
  border-radius: 4px;
  color: var(--color-text-secondary);
  font-size: 14px;
  line-height: 1.5;
  text-decoration: none;
  overflow-wrap: anywhere;
}

.outline-list a:hover,
.outline-list a:focus-visible,
.outline-list a[aria-current='location'] {
  background: var(--color-accent-soft);
  color: var(--color-primary);
}

.outline-list a[aria-current='location'] {
  border-inline-start-color: var(--color-primary);
  font-weight: 600;
}

@media (max-width: 760px) {
  .article-outline {
    position: static;
    max-height: 40dvh;
  }
}
</style>
