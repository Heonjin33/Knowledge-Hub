<script setup lang="ts">
import { ref, reactive, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import type { FormInstance } from 'ant-design-vue'
import { useUserStore } from '@/stores'
import * as userApi from '@/api'
import { getAvatarPlaceholder } from '@/utils/helpers'
import type { UpdateProfileRequest } from '@/types'

const router = useRouter()
const userStore = useUserStore()
const loading = ref(false)
const submitting = ref(false)

const formRef = ref<FormInstance>()

const formState = reactive<UpdateProfileRequest>({
  nickname: '',
  phone: '',
  avatar: '',
  gender: undefined
})

const previewAvatar = computed(() => {
  return formState.avatar || userStore.userProfile?.avatar || 
    getAvatarPlaceholder(formState.nickname || userStore.userProfile?.nickname || '')
})

const genderOptions = [
  { value: 0, label: '未知' },
  { value: 1, label: '男' },
  { value: 2, label: '女' }
]

const rules = {
  nickname: [
    { required: true, message: '请输入昵称', trigger: 'blur' },
    { min: 2, max: 20, message: '昵称长度在2-20个字符', trigger: 'blur' }
  ],
  phone: [
    { pattern: /^1[3-9]\d{9}$/, message: '请输入有效的手机号', trigger: 'blur' }
  ],
  gender: [
    { required: true, message: '请选择性别', trigger: 'change' }
  ]
}

onMounted(async () => {
  loading.value = true
  try {
    const profile = await userStore.fetchUserProfile()
    if (profile) {
      formState.nickname = profile.nickname
      formState.phone = profile.phone || ''
      formState.avatar = profile.avatar || ''
      formState.gender = profile.gender
    }
  } catch {
    message.error('获取用户信息失败')
  } finally {
    loading.value = false
  }
})

async function handleSubmit() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  
  submitting.value = true
  try {
    await userApi.updateProfile(formState)
    message.success('保存成功')
    router.push('/profile')
  } catch (error: unknown) {
    message.error(error instanceof Error ? error.message : '保存失败')
  } finally {
    submitting.value = false
  }
}

function handleCancel() {
  router.push('/profile')
}

async function handleAvatarChange(file: File) {
  if (!file) return
  
  const isImage = file.type.startsWith('image/')
  if (!isImage) {
    message.error('只能上传图片文件')
    return
  }
  
  const isLt2M = file.size < 2 * 1024 * 1024
  if (!isLt2M) {
    message.error('图片大小不能超过2MB')
    return
  }
  
  try {
    const res = await userApi.uploadAvatar(file)
    formState.avatar = res.data.data
    message.success('头像上传成功')
  } catch {
    message.error('头像上传失败')
  }
}
</script>

<template>
  <div class="edit-profile-page">
    <a-spin :spinning="loading">
      <div class="page-header">
        <h1 class="page-title">编辑资料</h1>
        <p class="page-subtitle">完善您的个人信息</p>
      </div>
      
      <a-card class="edit-card">
        <div class="avatar-upload-section">
          <div class="avatar-preview">
            <a-avatar :src="previewAvatar" :size="120" />
          </div>
          <div class="avatar-actions">
            <a-upload
              :before-upload="(file: File) => { handleAvatarChange(file); return false; }"
              :show-upload-list="false"
              accept="image/*"
            >
              <a-button>
                <template #icon><UploadOutlined /></template>
                更换头像
              </a-button>
            </a-upload>
            <p class="avatar-hint">支持 JPG、PNG 格式，文件小于 2MB</p>
          </div>
        </div>
        
        <a-divider />
        
        <a-form
          ref="formRef"
          :model="formState"
          :rules="rules"
          layout="vertical"
          @finish="handleSubmit"
        >
          <a-form-item name="nickname" label="昵称">
            <a-input
              v-model:value="formState.nickname"
              placeholder="请输入昵称"
              :maxlength="20"
              show-count
            />
          </a-form-item>
          
          <a-form-item name="phone" label="手机号">
            <a-input
              v-model:value="formState.phone"
              placeholder="请输入手机号（选填）"
              :maxlength="11"
            />
          </a-form-item>
          
          <a-form-item name="gender" label="性别">
            <a-radio-group v-model:value="formState.gender">
              <a-radio-button v-for="opt in genderOptions" :key="opt.value" :value="opt.value">
                {{ opt.label }}
              </a-radio-button>
            </a-radio-group>
          </a-form-item>
          
          <a-form-item>
            <div class="form-actions">
              <a-button @click="handleCancel">
                取消
              </a-button>
              <a-button type="primary" html-type="submit" :loading="submitting">
                保存
              </a-button>
            </div>
          </a-form-item>
        </a-form>
      </a-card>
    </a-spin>
  </div>
</template>

<script lang="ts">
import {
  UploadOutlined
} from '@ant-design/icons-vue'

export default {
  components: {
    UploadOutlined
  }
}
</script>

<style scoped>
.edit-profile-page {
  max-width: 600px;
  margin: 0 auto;
}

.page-header {
  margin-bottom: 24px;
}

.edit-card {
  border-radius: var(--radius-lg);
}

.avatar-upload-section {
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 16px 0;
}

.avatar-preview {
  flex-shrink: 0;
}

.avatar-preview :deep(.ant-avatar) {
  border: 4px solid var(--color-border-light);
}

.avatar-actions {
  flex: 1;
}

.avatar-hint {
  margin-top: 8px;
  font-size: 12px;
  color: var(--color-text-secondary);
}

.form-actions {
  display: flex;
  gap: 12px;
  justify-content: flex-end;
}

@media (max-width: 480px) {
  .avatar-upload-section {
    flex-direction: column;
    text-align: center;
  }
}
</style>
