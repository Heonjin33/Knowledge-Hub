import { markdown, markdownLanguage } from '@codemirror/lang-markdown'
import { HighlightStyle, syntaxHighlighting } from '@codemirror/language'
import { tags } from '@lezer/highlight'

export const markdownSource = [
  markdown({ base: markdownLanguage, pasteURLAsLink: false }),
  syntaxHighlighting(HighlightStyle.define([
    { tag: [tags.meta, tags.processingInstruction, tags.punctuation, tags.separator], class: 'cm-md-mark' },
    { tag: tags.heading, class: 'cm-md-heading' },
    { tag: tags.quote, class: 'cm-md-quote' },
    { tag: tags.strong, class: 'cm-md-strong' },
    { tag: tags.emphasis, class: 'cm-md-emphasis' },
    { tag: tags.strikethrough, class: 'cm-md-strike' },
    { tag: tags.list, class: 'cm-md-list' },
    { tag: tags.link, class: 'cm-md-link' },
    { tag: tags.url, class: 'cm-md-url' },
    { tag: [tags.monospace, tags.labelName], class: 'cm-md-code' },
    { tag: [tags.escape, tags.character], class: 'cm-md-escape' },
    { tag: tags.contentSeparator, class: 'cm-md-rule' },
  ])),
]
