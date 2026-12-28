<script setup lang="ts">
import { CalendarOutlined, FileTextOutlined, NotificationOutlined } from '@ant-design/icons-vue'
import { RouterLink } from 'vue-router'
import BrandMark from '@/components/layout/BrandMark.vue'

defineProps<{ title: string; description: string }>()
</script>

<template>
  <main class="auth-page">
    <div class="auth-shell">
      <section class="auth-form" aria-labelledby="auth-title">
        <RouterLink to="/login" class="auth-brand"><BrandMark /></RouterLink>
        <header class="auth-heading">
          <h1 id="auth-title">{{ title }}</h1>
          <p>{{ description }}</p>
        </header>
        <slot />
        <div class="auth-footer"><slot name="footer" /></div>
      </section>

      <aside class="auth-intro" aria-labelledby="auth-intro-title">
        <div class="intro-copy">
          <h2 id="auth-intro-title">班级资料与学习问答</h2>
          <p>查阅班级资料与日程，随时向 AI 助教提问。</p>
        </div>
        <div class="class-notebook" aria-hidden="true">
          <div class="notebook-page">
            <div class="notebook-title">班级空间</div>
            <div class="notebook-row"><NotificationOutlined />班级公告</div>
            <div class="notebook-row"><FileTextOutlined />共享文件</div>
            <div class="notebook-row"><CalendarOutlined />班级日历</div>
          </div>
        </div>
      </aside>
    </div>
  </main>
</template>

<style scoped>
.auth-page {
  display: grid;
  min-height: 100vh;
  min-height: 100dvh;
  align-items: center;
  padding: 32px var(--page-gutter);
}

.auth-shell {
  display: grid;
  width: min(100%, 1080px);
  grid-template-columns: minmax(0, 1fr) minmax(0, 0.94fr);
  margin-inline: auto;
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: 16px;
  background: var(--color-bg-white);
}

.auth-form {
  min-width: 0;
  padding: 40px clamp(24px, 4vw, 56px);
}

.auth-brand {
  display: inline-flex;
  margin-bottom: 28px;
  text-decoration: none;
}

.auth-heading {
  margin-bottom: 20px;
}

.auth-heading h1 {
  margin-bottom: 8px;
  font-size: clamp(26px, 4vw, 36px);
  font-weight: 700;
  line-height: 1.3;
}

.auth-heading p,
.auth-footer {
  color: var(--color-text-secondary);
  font-size: 14px;
}

.auth-footer {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding-top: 16px;
  margin-top: 16px;
  border-top: 1px solid var(--color-border-light);
}

.auth-footer :deep(a),
.auth-form :deep(.auth-text-link) {
  color: var(--color-primary);
  font-weight: 600;
}

.auth-form :deep(.ant-form-item) {
  margin-bottom: 16px;
}

.auth-form :deep(.ant-form-item:last-child) {
  margin-bottom: 0;
}

.auth-form :deep(.ant-tabs-nav) {
  margin-bottom: 20px;
}

.auth-form :deep(.ant-input-prefix) {
  margin-inline-end: 8px;
  color: var(--color-text-light);
}

.auth-form :deep(.auth-action-row) {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 16px;
}

.auth-form :deep(.code-input-wrapper) {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 8px;
}

.auth-form :deep(.auth-submit) {
  min-height: 44px;
  font-weight: 600;
}

.auth-form :deep(.password-strength) {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 8px;
  color: var(--color-text-secondary);
  font-size: 12px;
}

.auth-form :deep(.strength-bar) {
  flex: 1;
  height: 4px;
  overflow: hidden;
  border-radius: var(--radius-sm);
  background: var(--color-bg-gray);
}

.auth-form :deep(.strength-fill) {
  height: 100%;
}

.auth-form :deep(.password-hints) {
  margin-top: 8px;
  padding: 8px 12px;
  border-radius: var(--radius-md);
  background: var(--color-bg-gray);
  color: var(--color-text-secondary);
  font-size: 12px;
}

.auth-form :deep(.hint-list) {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 20px;
  margin: 4px 0 0;
  padding-inline-start: 16px;
}

.auth-form :deep(.hint-list li.active) {
  color: var(--color-success);
  font-weight: 600;
}

.auth-intro {
  display: flex;
  min-width: 0;
  flex-direction: column;
  justify-content: center;
  gap: 36px;
  padding: clamp(24px, 4vw, 56px);
  border-inline-start: 1px solid var(--color-border-light);
  background: var(--color-bg-feature);
  color: var(--color-text-primary);
}

.intro-copy h2 {
  margin-bottom: 12px;
  color: inherit;
  font-size: clamp(22px, 3vw, 30px);
  font-weight: 700;
  line-height: 1.4;
}

.intro-copy p {
  max-width: 24em;
  color: var(--color-text-secondary);
  font-size: 15px;
}

.class-notebook {
  position: relative;
  max-width: 360px;
  margin: 0 8px 8px 0;
}

.class-notebook::before {
  position: absolute;
  inset: 8px -8px -8px 8px;
  border-radius: var(--radius-lg);
  border: 1px solid var(--color-accent-line);
  background: var(--color-accent-soft);
  content: "";
}

.notebook-page {
  position: relative;
  padding: 20px 24px;
  border: 1px solid var(--color-border);
  border-inline-start: 4px solid var(--color-accent-line);
  border-radius: var(--radius-lg);
  background: var(--color-bg-white);
  color: var(--color-text-primary);
}

.notebook-title {
  margin-bottom: 8px;
  font-weight: 700;
}

.notebook-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-block: 12px;
  border-top: 1px solid var(--color-border-light);
  color: var(--color-text-secondary);
  font-size: 14px;
}

.notebook-row :deep(.anticon) {
  color: var(--color-primary);
  font-size: 16px;
}

@media (max-width: 760px) {
  .auth-shell {
    max-width: 496px;
    grid-template-columns: minmax(0, 1fr);
  }

  .auth-form {
    padding-block: 28px;
  }

  .auth-intro {
    display: none;
  }
}

@media (max-width: 400px) {
  .auth-form {
    padding-inline: 16px;
  }
}
</style>
