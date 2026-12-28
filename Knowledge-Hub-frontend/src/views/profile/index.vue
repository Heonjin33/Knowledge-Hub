<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { message, Modal } from 'ant-design-vue'
import { useUserStore } from '@/stores'
import { getAvatarPlaceholder, formatDate } from '@/utils/helpers'

const router = useRouter()
const userStore = useUserStore()
const loading = ref(true)

const profile = computed(() => userStore.userProfile)

const genderText = computed(() => {
  const gender = profile.value?.gender
  if (gender === 1) return '男'
  if (gender === 2) return '女'
  return '未知'
})

const isVipActive = computed(() => {
  if (!profile.value?.vip_expire_time) return false
  return new Date(profile.value.vip_expire_time) > new Date()
})

const vipStatusText = computed(() => {
  if (isVipActive.value) {
    return `VIP ${profile.value?.vip_level || 1} 级`
  }
  return '普通用户'
})

onMounted(async () => {
  try {
    await userStore.fetchUserProfile()
  } catch {
    message.error('获取用户信息失败')
  } finally {
    loading.value = false
  }
})

function goToEdit() {
  router.push('/profile/edit')
}

async function handleLogout() {
  Modal.confirm({
    title: '确认退出',
    content: '确定要退出登录吗？',
    okText: '确定',
    cancelText: '取消',
    async onOk() {
      try {
        await userStore.handleLogout()
        message.success('已退出登录')
        window.location.replace('/login')
      } catch {
        message.error('退出失败')
      }
    }
  })
}
</script>

<template>
  <div class="profile-page">
    <a-spin :spinning="loading">
      <div class="profile-header">
        <div class="header-left">
          <div class="avatar-section">
            <a-avatar
              :src="profile?.avatar || getAvatarPlaceholder(profile?.nickname || profile?.account || '')"
              :size="100"
              class="profile-avatar"
            />
            <div class="user-info">
              <h1 class="user-name">{{ profile?.nickname || profile?.account }}</h1>
              <p class="user-account">@{{ profile?.account }}</p>
              <a-tag :color="isVipActive ? 'gold' : 'default'" class="vip-tag">
                {{ vipStatusText }}
              </a-tag>
            </div>
          </div>
        </div>
        <div class="header-right">
          <a-button type="primary" @click="goToEdit">
            <template #icon><EditOutlined /></template>
            编辑资料
          </a-button>
        </div>
      </div>
      
      <div class="profile-content">
        <a-descriptions
          :column="{ xs: 1, sm: 2 }"
          bordered
          class="profile-descriptions"
        >
          <a-descriptions-item label="账号">
            {{ profile?.account }}
          </a-descriptions-item>
          <a-descriptions-item label="邮箱">
            {{ profile?.email }}
          </a-descriptions-item>
          <a-descriptions-item label="手机号">
            {{ profile?.phone || '未设置' }}
          </a-descriptions-item>
          <a-descriptions-item label="性别">
            {{ genderText }}
          </a-descriptions-item>
          <a-descriptions-item label="VIP到期时间">
            {{ profile?.vip_expire_time ? formatDate(profile.vip_expire_time) : '-' }}
          </a-descriptions-item>
        </a-descriptions>
        
        <div class="profile-actions">
          <a-card title="账号安全" class="action-card">
            <template #extra>
              <a @click="router.push('/profile/password')">修改密码</a>
            </template>
            <p class="action-description">定期修改密码，保障账号安全</p>
            <a-button @click="router.push('/profile/password')">
              <template #icon><LockOutlined /></template>
              修改密码
            </a-button>
          </a-card>
          
          <a-card title="退出登录" class="action-card danger-card">
            <p class="action-description">退出当前账号</p>
            <a-button danger @click="handleLogout">
              <template #icon><LogoutOutlined /></template>
              退出登录
            </a-button>
          </a-card>
        </div>
      </div>
    </a-spin>
  </div>
</template>

<script lang="ts">
import {
  EditOutlined,
  LockOutlined,
  LogoutOutlined
} from '@ant-design/icons-vue'

export default {
  components: {
    EditOutlined,
    LockOutlined,
    LogoutOutlined
  }
}
</script>

<style scoped>
.profile-page {
  max-width: 900px;
  margin: 0 auto;
}

.profile-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  background: var(--color-bg-white);
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
  padding: 32px;
  margin-bottom: 24px;
}

.avatar-section {
  display: flex;
  gap: 24px;
  align-items: center;
}

.profile-avatar :deep(.ant-avatar) {
  border: 4px solid var(--color-border-light);
}

.user-name {
  font-size: 24px;
  font-weight: 600;
  color: var(--color-text-primary);
  margin-bottom: 4px;
}

.user-account {
  font-size: 14px;
  color: var(--color-text-secondary);
  margin-bottom: 8px;
}

.vip-tag {
  font-weight: 500;
}

.profile-content {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.profile-descriptions {
  background: var(--color-bg-white);
  border-radius: var(--radius-lg);
  overflow: hidden;
}

.profile-actions {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 20px;
}

.action-card {
  border-radius: var(--radius-lg);
}

.action-description {
  color: var(--color-text-secondary);
  margin-bottom: 16px;
}

@media (max-width: 640px) {
  .profile-header {
    flex-direction: column;
    gap: 16px;
    padding: 16px;
  }
  
  .profile-actions {
    grid-template-columns: 1fr;
  }
  
  .avatar-section {
    gap: 12px;
  }
}
</style>
