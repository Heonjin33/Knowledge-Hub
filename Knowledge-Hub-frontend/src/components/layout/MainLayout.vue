<script setup lang="ts">
import { computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/stores'
import { getAvatarPlaceholder } from '@/utils/helpers'
import { DatabaseOutlined, ReadOutlined, RobotOutlined } from '@ant-design/icons-vue'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const navItems = computed(() => [
  {
    key: '/',
    icon: 'HomeOutlined',
    label: '首页'
  }
])

const selectedKeys = computed(() => {
  const path = route.path
  if (path.startsWith('/profile')) return ['/profile']
  if (path.startsWith('/classroom')) return ['/classroom']
  if (path.startsWith('/admin/rag')) return ['/admin/rag']
  return [path]
})

function handleMenuClick({ key }: { key: string }) {
  router.push(key)
}

async function handleLogout() {
  try {
    await userStore.handleLogout()
    window.location.replace('/login')
  } catch (error) {
    console.error('Logout failed:', error)
  }
}
</script>

<template>
  <a-layout class="main-layout">
    <a-layout-header class="header">
      <div class="header-content">
        <div class="logo" @click="router.push('/')">
          <div class="logo-icon">知</div>
          <span class="logo-text">知学</span>
        </div>
        
        <a-menu
          v-model:selectedKeys="selectedKeys"
          mode="horizontal"
          :items="navItems"
          @click="handleMenuClick"
          class="nav-menu"
        />

        <a-button
          class="ai-nav-button"
          :type="route.path.startsWith('/ai-assistant') ? 'primary' : 'text'"
          @click="router.push('/ai-assistant')"
        >
          <template #icon>
            <RobotOutlined />
          </template>
          AI 助教
        </a-button>

        <a-button
          class="classroom-nav-button"
          :type="route.path.startsWith('/classroom') ? 'primary' : 'text'"
          @click="router.push('/classroom')"
        >
          <template #icon>
            <ReadOutlined />
          </template>
          我的班级
        </a-button>

        <a-button
          v-if="userStore.isAdmin"
          class="rag-nav-button"
          :type="route.path.startsWith('/admin/rag') ? 'primary' : 'text'"
          @click="router.push('/admin/rag')"
        >
          <template #icon>
            <DatabaseOutlined />
          </template>
          RAG 知识库
        </a-button>
        
        <div class="header-right">
          <a-dropdown>
            <div class="user-info">
              <a-avatar 
                :src="userStore.userAvatar || getAvatarPlaceholder(userStore.userNickname)" 
                :size="36"
              />
              <span class="user-name">{{ userStore.userNickname }}</span>
            </div>
            <template #overlay>
              <a-menu>
                <a-menu-item key="profile" @click="router.push('/profile')">
                  个人资料
                </a-menu-item>
                <a-menu-item key="logout" @click="handleLogout" danger>
                  退出登录
                </a-menu-item>
              </a-menu>
            </template>
          </a-dropdown>
        </div>
      </div>
    </a-layout-header>
    
    <a-layout-content class="content">
      <div class="content-wrapper">
        <RouterView />
      </div>
      <footer class="copyright-footer">
        Copyright © Hyeonjin.
        <a href="https://github.com/Heonjin33" target="_blank" rel="noopener noreferrer">
          GitHub
        </a>
      </footer>
    </a-layout-content>
  </a-layout>
</template>

<style scoped>
.main-layout {
  min-height: 100vh;
  background: var(--color-bg-gray);
}

.header {
  background: var(--color-bg-white);
  padding: 0 24px;
  box-shadow: var(--shadow-sm);
  position: sticky;
  top: 0;
  z-index: 100;
  height: 64px;
  line-height: 64px;
}

.header-content {
  display: flex;
  align-items: center;
  height: 100%;
  max-width: 1400px;
  margin: 0 auto;
}

.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  margin-right: 48px;
}

.logo-icon {
  width: 36px;
  height: 36px;
  background: linear-gradient(135deg, var(--color-primary) 0%, var(--color-secondary) 100%);
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: white;
  font-weight: 700;
  font-size: 18px;
}

.logo-text {
  font-size: 20px;
  font-weight: 700;
  color: var(--color-text-primary);
  letter-spacing: 2px;
}

.nav-menu {
  flex: 1;
  border-bottom: none;
  background: transparent;
}

.ai-nav-button,
.classroom-nav-button,
.rag-nav-button {
  margin-right: 16px;
  border-radius: var(--radius-pill);
  font-weight: 500;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  padding: 8px 12px;
  border-radius: 8px;
  transition: background 0.2s;
}

.user-info:hover {
  background: var(--color-bg-gray);
}

.user-name {
  font-weight: 500;
  color: var(--color-text-primary);
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.content {
  padding: 24px;
}

.content-wrapper {
  max-width: 1400px;
  margin: 0 auto;
}

.copyright-footer {
  max-width: 1400px;
  margin: 20px auto 0;
  padding: 12px 0 4px;
  text-align: center;
  color: var(--color-text-secondary);
  font-size: 13px;
}

.copyright-footer a {
  color: var(--color-primary);
  font-weight: 500;
}
</style>
