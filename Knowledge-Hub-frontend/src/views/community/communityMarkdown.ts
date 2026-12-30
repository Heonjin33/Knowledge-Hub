import MarkdownIt from 'markdown-it'
import hljs from 'highlight.js/lib/core'
import bash from 'highlight.js/lib/languages/bash'
import c from 'highlight.js/lib/languages/c'
import cpp from 'highlight.js/lib/languages/cpp'
import csharp from 'highlight.js/lib/languages/csharp'
import css from 'highlight.js/lib/languages/css'
import go from 'highlight.js/lib/languages/go'
import java from 'highlight.js/lib/languages/java'
import javascript from 'highlight.js/lib/languages/javascript'
import json from 'highlight.js/lib/languages/json'
import python from 'highlight.js/lib/languages/python'
import rust from 'highlight.js/lib/languages/rust'
import sql from 'highlight.js/lib/languages/sql'
import typescript from 'highlight.js/lib/languages/typescript'
import xml from 'highlight.js/lib/languages/xml'
import yaml from 'highlight.js/lib/languages/yaml'

export const MAX_ARTICLE_IMAGES = 20
export const MAX_IMAGE_SIZE = 5 * 1024 * 1024
export const IMAGE_ACCEPT = 'image/jpeg,image/png,image/webp'

export interface MarkdownHeading {
  id: string
  level: number
  text: string
}

interface MarkdownEnvironment {
  headingIds: Set<string>
  headings: MarkdownHeading[]
}

export function isCommunityImageUrl(url: string) {
  return /^\/api\/media\/community\/[1-9]\d{0,18}$/.test(url)
}

const highlighter = hljs.newInstance()
for (const [name, grammar] of Object.entries({
  bash, c, cpp, csharp, css, go, java, javascript, json, python, rust, sql, typescript, xml, yaml,
})) {
  highlighter.registerLanguage(name, grammar)
}
highlighter.registerAliases(['mysql', 'postgresql', 'sqlite'], { languageName: 'sql' })

const markdown = new MarkdownIt({
  html: false,
  highlight(code, language) {
    const lang = language.toLowerCase()
    return lang && highlighter.getLanguage(lang)
      ? highlighter.highlight(code, { language: lang, ignoreIllegals: true }).value
      : ''
  },
})

markdown.renderer.rules.table_open = (tokens, index, options, _env, renderer) =>
  '<div class="markdown-table-scroll">' + renderer.renderToken(tokens, index, options)
markdown.renderer.rules.table_close = (tokens, index, options, _env, renderer) =>
  renderer.renderToken(tokens, index, options) + '</div>\n'
// 先解析目的地址，再由渲染规则限制可访问的 URL。
markdown.validateLink = () => true
const renderImage = markdown.renderer.rules.image!
markdown.renderer.rules.image = (tokens, index, options, env, renderer) => {
  const token = tokens[index]
  const source = token.attrGet('src') ?? ''
  if (!isCommunityImageUrl(source)) {
    const alt = renderer.renderInlineAsText(token.children ?? [], options, env)
    return markdown.utils.escapeHtml(alt ? '[图片：' + alt + ']' : '[图片]')
  }
  token.attrSet('loading', 'lazy')
  token.attrSet('decoding', 'async')
  return renderImage(tokens, index, options, env, renderer)
}

markdown.renderer.rules.link_open = (tokens, index, options, _env, renderer) => {
  const token = tokens[index]
  const href = token.attrGet('href') ?? ''
  if (/^https?:\/\//i.test(href)) {
    token.attrSet('rel', 'noopener noreferrer')
    token.attrSet('target', '_blank')
  } else if (!href.startsWith('#')) {
    token.tag = 'span'
    token.attrs = null
    const closing = tokens.slice(index + 1).find(candidate => candidate.type === 'link_close')
    if (closing) closing.tag = 'span'
  }
  return renderer.renderToken(tokens, index, options)
}

markdown.renderer.rules.heading_open = (tokens, index, options, env, renderer) => {
  const inlineTokens = tokens[index + 1]?.children ?? []
  const text = inlineTokens.filter(token => token.type === 'text' || token.type === 'code_inline')
    .map(token => token.content).join('')
  const slug = text.toLowerCase().trim().replace(/\s+/gu, '-').replace(/[^\p{L}\p{N}_-]/gu, '') || 'heading'
  const { headingIds, headings } = env as MarkdownEnvironment
  let id = slug
  for (let repeat = 2; headingIds.has(id); repeat++) id = slug + '-' + repeat
  headingIds.add(id)
  const heading = tokens[index]
  const label = inlineTokens.map(token => token.type === 'code_inline'
    ? token.content
    : renderer.renderInlineAsText([token], options, env)).join('').replace(/\s+/gu, ' ').trim()
  headings.push({ id, level: Number(heading.tag.slice(1)), text: label || '未命名标题' })
  heading.attrSet('id', id)
  heading.attrSet('tabindex', '-1')
  return renderer.renderToken(tokens, index, options)
}

export function renderCommunityMarkdown(source: string) {
  const env: MarkdownEnvironment = { headingIds: new Set(), headings: [] }
  const html = markdown.render(source, env)
  return { html, headings: env.headings }
}

export function inspectCommunityImages(source: string) {
  const images = markdown.parse(source, {})
    .flatMap(token => token.children ?? [])
    .filter(token => token.type === 'image')
  return {
    count: images.length,
    invalid: images.some(token => !isCommunityImageUrl(token.attrGet('src') ?? '')),
  }
}
