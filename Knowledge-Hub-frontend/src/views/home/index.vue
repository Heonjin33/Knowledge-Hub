<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { ArrowRightOutlined, DatabaseOutlined, MessageOutlined, TeamOutlined, UserOutlined } from '@ant-design/icons-vue'
import { RouterLink } from 'vue-router'
import { useUserStore } from '@/stores'

const userStore = useUserStore()
onMounted(() => {
  void userStore.fetchLoginUser()
})

const destinations = computed(() => [
  {
    to: '/classroom',
    title: '我的班级',
    description: '查看班级公告、共享文件和日历',
    icon: TeamOutlined,
  },
  {
    to: '/profile',
    title: '个人资料',
    description: '管理个人信息和账号安全',
    icon: UserOutlined,
  },
  ...(userStore.isAdmin ? [{
    to: '/admin/rag',
    title: 'RAG 知识库',
    description: '管理文档、知识入库和检索测试',
    icon: DatabaseOutlined,
  }] : []),
])
</script>

<template>
  <div class="home-page">
    <header class="home-head">
      <h1 class="page-title">学习工作台</h1>
      <p class="page-subtitle">进入班级空间、查阅学习资料，或向 AI 助教提问。</p>
    </header>

    <div class="home-grid">
      <section class="study-feature" aria-labelledby="study-title">
        <div class="feature-copy">
          <MessageOutlined class="feature-icon" aria-hidden="true" />
          <h2 id="study-title">AI 助教</h2>
          <p>带着一道题、一段课堂内容或一个概念开始。你可以在会话里继续追问，或回看历史对话。</p>
          <RouterLink to="/ai-assistant" class="feature-link">
            打开 AI 助教
            <ArrowRightOutlined aria-hidden="true" />
          </RouterLink>
        </div>
      </section>

      <section class="study-index" aria-labelledby="index-title">
        <h2 id="index-title">学习与管理</h2>
        <ul>
          <li v-for="item in destinations" :key="item.to">
            <RouterLink :to="item.to" class="index-row">
              <component :is="item.icon" class="index-icon" aria-hidden="true" />
              <span>
                <strong>{{ item.title }}</strong>
                <span class="index-description">{{ item.description }}</span>
              </span>
              <ArrowRightOutlined class="index-arrow" aria-hidden="true" />
            </RouterLink>
          </li>
        </ul>
      </section>
    </div>
  </div>
</template>

<style scoped>
.home-page {
  padding-top: 16px;
}

.home-head {
  margin-bottom: 28px;
}

.home-head .page-title {
  font-size: clamp(28px, 4vw, 40px);
  margin-bottom: 8px;
}

.home-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr);
  gap: 20px;
  align-items: start;
}

.study-feature {
  display: flex;
  min-height: 296px;
  align-items: center;
  padding: 36px 40px;
  border: 1px solid var(--color-border-light);
  border-inline-start: 4px solid var(--color-accent-line);
  border-radius: var(--radius-lg);
  background: var(--color-bg-feature);
  color: var(--color-text-primary);
}

.feature-copy {
  max-width: 420px;
}

.feature-icon {
  display: inline-flex;
  margin-bottom: 20px;
  color: var(--color-primary);
  font-size: 24px;
}

.feature-copy h2 {
  margin-bottom: 8px;
  color: inherit;
  font-size: clamp(24px, 3vw, 32px);
  font-weight: 700;
}

.feature-copy p {
  margin-bottom: 24px;
  color: var(--color-text-secondary);
  line-height: 1.7;
}

.feature-link {
  display: inline-flex;
  min-height: 40px;
  align-items: center;
  gap: 12px;
  padding: 8px 12px;
  border-radius: var(--radius-md);
  background: var(--color-primary);
  color: var(--color-bg-white);
  font-weight: 600;
  font-size: 14px;
  text-decoration: none;
  transition: background var(--ease-ui);
}

.feature-link:hover {
  background: var(--color-primary-hover);
  color: var(--color-bg-white);
}

.study-index {
  padding: 24px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
  background: var(--color-bg-white);
}

.study-index h2 {
  margin-bottom: 8px;
  font-size: 16px;
  font-weight: 700;
}

.study-index ul {
  margin: 0;
  padding: 0;
  list-style: none;
}

.study-index li + li {
  border-top: 1px solid var(--color-border-light);
}

.index-row {
  display: grid;
  grid-template-columns: 20px minmax(0, 1fr) auto;
  gap: 12px;
  min-height: 72px;
  align-items: center;
  padding: 12px 8px;
  border-radius: var(--radius-md);
  color: var(--color-text-primary);
  text-decoration: none;
  transition: background var(--ease-ui), color var(--ease-ui);
}

.index-row:hover {
  background: var(--color-bg-gray);
  color: var(--color-primary);
}

.index-row strong,
.index-description {
  display: block;
}

.index-row strong {
  font-size: 15px;
  font-weight: 600;
}

.index-description {
  color: var(--color-text-secondary);
  font-size: 13px;
}

.index-icon,
.index-arrow {
  color: var(--color-text-light);
  font-size: 16px;
}

@media (max-width: 740px) {
  .home-page {
    padding-top: 0;
  }

  .home-grid {
    grid-template-columns: minmax(0, 1fr);
    gap: 16px;
  }

  .study-feature {
    min-height: auto;
    padding: 24px;
  }

  .study-index {
    padding: 16px;
  }
}
</style>
