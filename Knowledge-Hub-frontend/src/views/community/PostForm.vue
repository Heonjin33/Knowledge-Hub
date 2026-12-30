<script setup lang="ts">
import { computed } from 'vue'

const whitespace = /[\p{White_Space}\u001c-\u001f]/u

const props = withDefaults(defineProps<{
  inputId: string
  label: string
  submitLabel: string
  placeholder?: string
  busy: boolean
  error: string
  maxLength?: number
  hideLabel?: boolean
  hideCount?: boolean
}>(), { maxLength: 1000 })
const content = defineModel<string>({ required: true })
const emit = defineEmits<{ submit: [content: string] }>()

const length = computed(() => {
  // 和后端一样按 Unicode 码点计数，首尾空白不占正文长度。
  const characters = Array.from(content.value)
  let start = 0
  let end = characters.length
  while (start < end && whitespace.test(characters[start])) start++
  while (start < end && whitespace.test(characters[end - 1])) end--
  return end - start
})
const tooLong = computed(() => length.value > props.maxLength)
const errorMessage = computed(() => {
  if (!tooLong.value) return props.error
  return props.hideCount ? '正文过长，请缩短后再提交' : `正文最多 ${props.maxLength} 字`
})
const descriptionIds = computed(() => [
  !props.hideCount && `${props.inputId}-count`,
  errorMessage.value && `${props.inputId}-error`,
].filter(Boolean).join(' ') || undefined)
const canSubmit = computed(() => length.value > 0 && !tooLong.value && !props.busy)

function submit() {
  if (canSubmit.value) emit('submit', content.value)
}
</script>

<template>
  <form class="post-form" @submit.prevent="submit">
    <label v-if="!hideLabel" :for="inputId" class="post-label">{{ label }}</label>
    <a-textarea
      :id="inputId"
      v-model:value="content"
      :placeholder="placeholder"
      :auto-size="{ minRows: 3, maxRows: 10 }"
      :readonly="busy"
      :status="errorMessage ? 'error' : undefined"
      :aria-label="hideLabel ? label : undefined"
      :aria-invalid="Boolean(errorMessage)"
      :aria-describedby="descriptionIds"
    />

    <p v-if="errorMessage" :id="`${inputId}-error`" class="form-error" role="alert">
      {{ errorMessage }}
    </p>

    <div class="form-footer">
      <span v-if="!hideCount" :id="`${inputId}-count`" class="character-count" :class="{ 'form-error': tooLong }">
        {{ length }} / {{ maxLength }}
      </span>
      <div class="form-actions">
        <slot name="secondary" />
        <a-button class="community-button" type="primary" html-type="submit" :loading="busy" :disabled="!canSubmit">
          {{ submitLabel }}
        </a-button>
      </div>
    </div>
  </form>
</template>

<style scoped>
.post-form {
  display: grid;
  min-width: 0;
  gap: 10px;
}

.post-label {
  font-weight: 600;
  color: var(--color-text-primary);
}

.post-form :deep(textarea.ant-input) {
  font-size: 16px;
  line-height: 1.6;
  resize: vertical;
}

.form-footer,
.form-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.form-actions {
  margin-inline-start: auto;
}

.character-count {
  color: var(--color-text-light);
  font-size: 13px;
}

.form-error {
  color: var(--color-error);
  overflow-wrap: anywhere;
}
</style>
