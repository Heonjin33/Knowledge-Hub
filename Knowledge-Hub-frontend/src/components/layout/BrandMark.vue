<template>
  <span class="brand">
    <img class="brand-mark" src="/zhixue-logo.png" alt="" width="36" height="36" />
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
  flex: none;
  object-fit: contain;
}
</style>
