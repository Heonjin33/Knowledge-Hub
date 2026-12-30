<script lang="ts">
import { shallowRef } from 'vue'
import { businessDay } from './communityDate'

const today = shallowRef(businessDay(new Date()))
let users = 0
let clock: number | undefined

function schedule() {
  today.value = businessDay(new Date())
  clock = window.setTimeout(schedule, 60_000 - Date.now() % 60_000)
}
</script>

<script setup lang="ts">
import { computed, onMounted, onUnmounted } from 'vue'
import { formatCommunityDate } from './communityDate'

const props = defineProps<{ value: string }>()
const label = computed(() => formatCommunityDate(props.value, today.value))

onMounted(() => {
  if (++users === 1) schedule()
})
onUnmounted(() => {
  if (--users === 0) window.clearTimeout(clock)
})
</script>

<template>
  <time :datetime="value" :title="value.replace('T', ' ')">{{ label }}</time>
</template>
