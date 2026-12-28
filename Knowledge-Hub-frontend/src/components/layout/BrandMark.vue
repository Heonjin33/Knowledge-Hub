<template>
  <span class="brand">
    <span class="brand-mark" aria-hidden="true">知</span>
    <span>知学</span>
  </span>
</template>

<style scoped>
.brand {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--color-text-primary);
  font-size: 20px;
  font-weight: 700;
  white-space: nowrap;
}

.brand-mark {
  display: grid;
  width: 32px;
  height: 32px;
  place-items: center;
  border-radius: var(--radius-md);
  color: white;
  background: var(--color-primary);
  font-size: 16px;
}
</style>
