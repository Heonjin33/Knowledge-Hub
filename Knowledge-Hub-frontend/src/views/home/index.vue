<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useUserStore } from '@/stores'
import { getAvatarPlaceholder } from '@/utils/helpers'

const userStore = useUserStore()
const loading = ref(true)

onMounted(async () => {
  try {
    await userStore.fetchLoginUser()
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="home-page">
    <a-spin :spinning="loading">
      <div class="welcome-section">
        <div class="welcome-content">
          <h1 class="welcome-title">
            欢迎回来，{{ userStore.userNickname || '知友' }}！
          </h1>
          <p class="welcome-subtitle">
            探索知识，启迪智慧，成就未来
          </p>
        </div>
        
        <div class="user-avatar-large">
          <a-avatar
            :src="userStore.userAvatar || getAvatarPlaceholder(userStore.userNickname)"
            :size="80"
          />
        </div>
      </div>
      
      <div class="dashboard-grid">
        <div class="dashboard-card">
          <div class="card-icon card-icon-purple">
            <BookOutlined />
          </div>
          <div class="card-content">
            <h3>我的课程</h3>
            <p class="card-description">开始学习之旅</p>
          </div>
        </div>
        
        <div class="dashboard-card">
          <div class="card-icon card-icon-blue">
            <TeamOutlined />
          </div>
          <div class="card-content">
            <h3>学习小组</h3>
            <p class="card-description">与同伴一起进步</p>
          </div>
        </div>
        
        <div class="dashboard-card">
          <div class="card-icon card-icon-green">
            <TrophyOutlined />
          </div>
          <div class="card-content">
            <h3>学习成就</h3>
            <p class="card-description">查看你的进步</p>
          </div>
        </div>
        
        <div class="dashboard-card">
          <div class="card-icon card-icon-orange">
            <HeartOutlined />
          </div>
          <div class="card-content">
            <h3>我的收藏</h3>
            <p class="card-description">珍藏喜欢的知识</p>
          </div>
        </div>
      </div>
    </a-spin>
  </div>
</template>

<script lang="ts">
import {
  BookOutlined,
  TeamOutlined,
  TrophyOutlined,
  HeartOutlined
} from '@ant-design/icons-vue'

export default {
  components: {
    BookOutlined,
    TeamOutlined,
    TrophyOutlined,
    HeartOutlined
  }
}
</script>

<style scoped>
.home-page {
  padding: 8px;
}

.welcome-section {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: linear-gradient(135deg, var(--color-primary) 0%, var(--color-secondary) 100%);
  border-radius: var(--radius-lg);
  padding: 40px;
  color: white;
  margin-bottom: 24px;
}

.welcome-title {
  font-size: 32px;
  font-weight: 600;
  margin-bottom: 8px;
}

.welcome-subtitle {
  font-size: 16px;
  opacity: 0.9;
}

.user-avatar-large :deep(.ant-avatar) {
  border: 4px solid rgba(255, 255, 255, 0.3);
}

.dashboard-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 20px;
  margin-bottom: 32px;
}

.dashboard-card {
  background: var(--color-bg-white);
  border-radius: var(--radius-lg);
  padding: 24px;
  display: flex;
  align-items: flex-start;
  gap: 16px;
  box-shadow: var(--shadow-sm);
  border: 1px solid var(--color-border-light);
  transition: all 0.3s ease;
  cursor: pointer;
}

.dashboard-card:hover {
  transform: translateY(-4px);
  box-shadow: var(--shadow-md);
}

.card-icon {
  width: 48px;
  height: 48px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  color: white;
}

.card-icon-purple {
  background: linear-gradient(135deg, #7545E6 0%, #9b6ef0 100%);
}

.card-icon-blue {
  background: linear-gradient(135deg, #005DFF 0%, #3d7fff 100%);
}

.card-icon-green {
  background: linear-gradient(135deg, #52C41A 0%, #73d13d 100%);
}

.card-icon-orange {
  background: linear-gradient(135deg, #FA8C16 0%, #ffc53d 100%);
}

.card-content h3 {
  font-size: 16px;
  font-weight: 600;
  color: var(--color-text-primary);
  margin-bottom: 4px;
}

.card-description {
  font-size: 13px;
  color: var(--color-text-secondary);
}

@media (max-width: 1024px) {
  .dashboard-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 640px) {
  .dashboard-grid {
    grid-template-columns: 1fr;
  }
  
  .welcome-section {
    flex-direction: column;
    text-align: center;
    gap: 24px;
  }
}
</style>
