<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import { DatabaseOutlined, DownOutlined, GlobalOutlined, HomeOutlined, MessageOutlined, TeamOutlined } from '@ant-design/icons-vue'
import BrandMark from '@/components/layout/BrandMark.vue'
import { useUserStore } from '@/stores'

const route = useRoute()
const userStore = useUserStore()
const navOpen = ref(false)
const navToggle = ref<HTMLButtonElement>()
const navItems = computed(() => [
  { to: '/', label: '首页', icon: HomeOutlined },
  { to: '/ai-assistant', label: 'AI 助教', icon: MessageOutlined },
  { to: '/classroom', label: '我的班级', icon: TeamOutlined },
  { to: '/community', label: '动态广场', icon: GlobalOutlined },
  ...(userStore.isAdmin
    ? [{ to: '/admin/rag', label: 'RAG 知识库', icon: DatabaseOutlined }]
    : []),
])

watch(() => route.path, () => {
  navOpen.value = false
})

function isActive(path: string) {
  return route.path === path || (path !== '/' && route.path.startsWith(path + '/'))
}

function dismissNav() {
  if (!navOpen.value) return
  navOpen.value = false
  navToggle.value?.focus()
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
  <div class="main-layout">
    <a class="skip-link" href="#workspace">跳到主要内容</a>
    <header class="site-header" @keydown.esc="dismissNav">
      <div class="header-content">
        <RouterLink to="/" class="brand-link" @click="navOpen = false">
          <BrandMark />
        </RouterLink>

        <button
          ref="navToggle"
          class="nav-toggle"
          type="button"
          :class="{ 'is-open': navOpen }"
          :aria-expanded="navOpen"
          :aria-label="navOpen ? '关闭导航' : '打开导航'"
          aria-controls="workspace-nav"
          @click="navOpen = !navOpen"
        >
          <span class="menu-icon" aria-hidden="true"><span></span><span></span></span>
        </button>

        <nav id="workspace-nav" class="site-nav" :class="{ 'is-open': navOpen }" aria-label="工作台导航">
          <RouterLink
            v-for="item in navItems"
            :key="item.to"
            :to="item.to"
            :class="{ 'is-active': isActive(item.to) }"
            @click="navOpen = false"
          >
            <component :is="item.icon" aria-hidden="true" />
            <span>{{ item.label }}</span>
          </RouterLink>
        </nav>

        <a-dropdown :trigger="['click']" placement="bottomRight">
          <button type="button" class="account-button" aria-label="账户菜单" aria-haspopup="menu">
            <a-avatar :src="userStore.userAvatar || undefined" :size="28" class="account-avatar">
              {{ userStore.userNickname.trim().slice(0, 1) || '知' }}
            </a-avatar>
            <span class="account-name">{{ userStore.userNickname }}</span>
            <DownOutlined class="account-chevron" aria-hidden="true" />
          </button>
          <template #overlay>
            <a-menu>
              <a-menu-item key="profile">
                <RouterLink to="/profile">个人资料</RouterLink>
              </a-menu-item>
              <a-menu-item key="logout" danger @click="handleLogout">
                退出登录
              </a-menu-item>
            </a-menu>
          </template>
        </a-dropdown>
      </div>
    </header>

    <main id="workspace" class="workspace" tabindex="-1">
      <RouterView />
    </main>

    <footer class="site-footer">
      <span>Copyright © Hyeonjin.</span>
      <a href="https://github.com/Heonjin33" target="_blank" rel="noopener noreferrer">GitHub</a>
    </footer>
  </div>
</template>

<style scoped>
.main-layout {
  display: flex;
  min-height: 100vh;
  min-height: 100dvh;
  flex-direction: column;
}

.site-header {
  position: sticky;
  top: 0;
  z-index: 100;
  border-bottom: 1px solid var(--color-border-light);
  background: var(--color-bg-white);
}

:global(html:has(.detail-layout--assistant-open)) {
  scrollbar-gutter: auto;
}

.header-content {
  display: flex;
  align-items: center;
  gap: 28px;
  height: calc(var(--header-height) - 1px);
}

.header-content,
.workspace,
.site-footer {
  width: 100%;
  max-width: 1472px;
  margin-inline: auto;
  padding-inline: var(--page-gutter);
  box-sizing: border-box;
}

.brand-link {
  display: inline-flex;
  text-decoration: none;
}

.site-nav {
  display: flex;
  align-items: center;
  flex: 1;
  gap: 4px;
  min-width: 0;
}

.site-nav a,
.account-button,
.nav-toggle {
  display: inline-flex;
  align-items: center;
  border: 0;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--nav-item-font-size);
  text-decoration: none;
  transition: background var(--ease-ui), color var(--ease-ui);
}

.site-nav a {
  height: var(--nav-item-height);
  gap: 8px;
  padding-inline: var(--nav-item-padding);
  white-space: nowrap;
}

.site-nav :deep(.anticon) {
  font-size: 16px;
}

.site-nav a:hover,
.account-button:hover,
.nav-toggle:hover {
  background: var(--color-bg-gray);
  color: var(--color-text-primary);
}

.site-nav a.is-active {
  background: var(--color-accent-soft);
  color: var(--color-primary);
  font-weight: 600;
}

.account-button {
  gap: 8px;
  padding: 4px 8px;
  margin-inline-start: auto;
  cursor: pointer;
}

.account-avatar {
  flex: none;
  background: var(--color-accent-soft);
  color: var(--color-primary);
}

.account-name {
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.account-chevron {
  font-size: 12px;
}

.nav-toggle {
  display: none;
}

.workspace {
  flex: 1;
  min-width: 0;
  padding-block: 32px;
}

.main-layout:has(.detail-layout--assistant-open) > .workspace {
  flex: none;
  max-width: none;
  height: calc(100dvh - var(--header-height));
  padding: 0;
}

.main-layout:has(.detail-layout--assistant-open) > .site-footer {
  display: none;
}

.site-footer {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding-bottom: 20px;
  color: var(--color-text-light);
  font-size: 12px;
}

.skip-link {
  position: fixed;
  z-index: 101;
  top: 8px;
  left: 8px;
  padding: 8px 12px;
  transform: translateY(calc(-100% - 12px));
  border-radius: var(--radius-md);
  background: var(--color-bg-white);
}

.skip-link:focus {
  transform: none;
}

@media (max-width: 840px) {
  .header-content {
    gap: 12px;
  }

  .nav-toggle {
    display: inline-grid;
    width: 44px;
    height: 44px;
    place-items: center;
    cursor: pointer;
  }

  .menu-icon {
    display: grid;
    width: 20px;
    height: 20px;
    place-items: center;
  }

  .menu-icon span {
    grid-area: 1 / 1;
    width: 16px;
    height: 2px;
    border-radius: 1px;
    background: currentColor;
    transform: translateY(-3px);
    transition: transform var(--ease-ui);
  }

  .menu-icon span + span {
    transform: translateY(3px);
  }

  .nav-toggle.is-open .menu-icon span {
    transform: rotate(45deg);
  }

  .nav-toggle.is-open .menu-icon span + span {
    transform: rotate(-45deg);
  }

  .site-nav {
    display: none;
    position: absolute;
    inset-inline: 0;
    top: 100%;
    padding: 8px var(--page-gutter) 12px;
    flex-direction: column;
    align-items: stretch;
    border-bottom: 1px solid var(--color-border);
    background: var(--color-bg-white);
  }

  .site-nav.is-open {
    display: flex;
  }
}

@media (max-width: 740px) {
  .workspace {
    padding-block: 20px;
  }
}

@media (max-width: 400px) {
  .account-name {
    max-width: 84px;
  }
}
</style>
