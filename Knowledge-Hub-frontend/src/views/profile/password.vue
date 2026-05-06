<script setup lang="ts">
import { ref, reactive, computed } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import type { FormInstance } from 'ant-design-vue'
import { useUserStore } from '@/stores'
import * as userApi from '@/api'
import { isPasswordStrongEnough } from '@/utils/helpers'
import type { UpdatePasswordRequest } from '@/types'

const router = useRouter()
const userStore = useUserStore()
const loading = ref(false)
const sendCodeLoading = ref(false)
const countdown = ref(0)
let countdownTimer: ReturnType<typeof setInterval> | null = null

const formRef = ref<FormInstance>()

const formState = reactive<UpdatePasswordRequest>({
  oldPassword: '',
  newPassword: '',
  confirmNewPassword: '',
  code: ''
})

const passwordStrength = computed(() => {
  let s = 0
  if (formState.newPassword.length >= 6) s++
  if (/[0-9]/.test(formState.newPassword)) s++
  if (/[A-Z]/.test(formState.newPassword)) s++
  if (/[a-z]/.test(formState.newPassword)) s++
  if (/[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>\/?]/.test(formState.newPassword)) s++
  return s
})

const strengthLabel = computed(() => {
  const level = passwordStrength.value
  if (level <= 2) return { text: '弱', color: '#FF4D4F' }
  if (level <= 3) return { text: '中等', color: '#FAAD14' }
  return { text: '强', color: '#52C41A' }
})

const strengthPercent = computed(() => (passwordStrength.value / 5) * 100)

const passwordChecks = computed(() => ({
  hasLength: formState.newPassword.length >= 6,
  hasNumber: /[0-9]/.test(formState.newPassword),
  hasUppercase: /[A-Z]/.test(formState.newPassword),
  hasLowercase: /[a-z]/.test(formState.newPassword),
  hasSpecial: /[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>\/?]/.test(formState.newPassword)
}))

const validateConfirmPassword = (_rule: unknown, value: string) => {
  if (value !== formState.newPassword) {
    return Promise.reject('两次输入的密码不一致')
  }
  return Promise.resolve()
}

const rules = {
  oldPassword: [
    { required: true, message: '请输入旧密码', trigger: 'blur' }
  ],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, message: '密码至少6个字符', trigger: 'blur' },
    {
      validator: (_rule: unknown, value: string) => {
        if (value && !isPasswordStrongEnough(value)) {
          return Promise.reject('密码需至少6个字符，且包含数字、大写字母、小写字母、特殊符号中的至少3种')
        }
        return Promise.resolve()
      },
      trigger: 'blur'
    }
  ],
  confirmNewPassword: [
    { required: true, message: '请确认新密码', trigger: 'blur' },
    { validator: validateConfirmPassword, trigger: 'blur' }
  ],
  code: [
    { required: true, message: '请输入验证码', trigger: 'blur' },
    { len: 6, message: '验证码为6位数字', trigger: 'blur' }
  ]
}

async function handleSendCode() {
  sendCodeLoading.value = true
  try {
    await userApi.sendChangePasswordCode()
    message.success('验证码已发送，请查收邮件')
    
    countdown.value = 60
    countdownTimer = setInterval(() => {
      countdown.value--
      if (countdown.value <= 0 && countdownTimer) {
        clearInterval(countdownTimer)
        countdownTimer = null
      }
    }, 1000)
  } catch (error: unknown) {
    message.error(error instanceof Error ? error.message : '发送验证码失败')
  } finally {
    sendCodeLoading.value = false
  }
}

async function handleSubmit() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  
  loading.value = true
  try {
    const account = userStore.loginUser?.account
    await userApi.updatePassword(formState)
    message.success('密码修改成功，请重新登录')
    await userStore.handleLogout()
    router.replace({
      path: '/login',
      query: { autoFill: 'true', account }
    })
  } catch (error: unknown) {
    message.error(error instanceof Error ? error.message : '修改失败')
  } finally {
    loading.value = false
  }
}

function handleCancel() {
  router.push('/profile')
}
</script>

<template>
  <div class="change-password-page">
    <div class="page-header">
      <h1 class="page-title">修改密码</h1>
      <p class="page-subtitle">定期修改密码，保障账号安全</p>
    </div>
    
    <a-card class="password-card">
      <a-form
        ref="formRef"
        :model="formState"
        :rules="rules"
        layout="vertical"
        @finish="handleSubmit"
      >
        <a-form-item name="oldPassword" label="旧密码">
          <a-input-password
            v-model:value="formState.oldPassword"
            placeholder="请输入旧密码"
            :maxlength="32"
          />
        </a-form-item>
        
        <a-form-item name="newPassword" label="新密码">
          <a-input-password
            v-model:value="formState.newPassword"
            placeholder="请输入新密码"
            :maxlength="32"
          />
          <div v-if="formState.newPassword" class="password-strength">
            <div class="strength-bar">
              <div 
                class="strength-fill" 
                :style="{ width: strengthPercent + '%', backgroundColor: strengthLabel.color }"
              />
            </div>
            <span class="strength-text" :style="{ color: strengthLabel.color }">
              {{ strengthLabel.text }}
            </span>
          </div>
          <div class="password-requirements">
            <p class="requirements-title">密码要求（至少满足3种）：</p>
            <ul class="requirements-list">
              <li :class="{ active: passwordChecks.hasLength }">至少6个字符</li>
              <li :class="{ active: passwordChecks.hasNumber }">包含数字</li>
              <li :class="{ active: passwordChecks.hasUppercase }">包含大写字母</li>
              <li :class="{ active: passwordChecks.hasLowercase }">包含小写字母</li>
              <li :class="{ active: passwordChecks.hasSpecial }">包含特殊符号</li>
            </ul>
          </div>
        </a-form-item>
        
        <a-form-item name="confirmNewPassword" label="确认新密码">
          <a-input-password
            v-model:value="formState.confirmNewPassword"
            placeholder="请再次输入新密码"
            :maxlength="32"
          />
        </a-form-item>
        
        <a-form-item name="code" label="邮箱验证码">
          <div class="code-input-wrapper">
            <a-input
              v-model:value="formState.code"
              placeholder="请输入6位验证码"
              :maxlength="6"
              style="flex: 1"
            >
              <template #prefix>
                <SafetyOutlined style="color: #8A919C" />
              </template>
            </a-input>
            <a-button
              :loading="sendCodeLoading"
              :disabled="countdown > 0"
              @click="handleSendCode"
              class="send-code-btn"
            >
              {{ countdown > 0 ? `${countdown}s后重试` : '获取验证码' }}
            </a-button>
          </div>
          <p class="code-hint">验证码将发送到您绑定的邮箱</p>
        </a-form-item>
        
        <a-form-item>
          <div class="form-actions">
            <a-button @click="handleCancel">
              取消
            </a-button>
            <a-button type="primary" html-type="submit" :loading="loading">
              确认修改
            </a-button>
          </div>
        </a-form-item>
      </a-form>
    </a-card>
  </div>
</template>

<script lang="ts">
import { SafetyOutlined } from '@ant-design/icons-vue'

export default {
  components: {
    SafetyOutlined
  }
}
</script>

<style scoped>
.change-password-page {
  max-width: 600px;
  margin: 0 auto;
}

.page-header {
  margin-bottom: 24px;
}

.password-card {
  border-radius: var(--radius-lg);
}

.password-strength {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 8px;
}

.strength-bar {
  flex: 1;
  height: 4px;
  background: var(--color-border);
  border-radius: 2px;
  overflow: hidden;
}

.strength-fill {
  height: 100%;
  transition: all 0.3s ease;
}

.strength-text {
  font-size: 12px;
  font-weight: 500;
}

.password-requirements {
  margin-top: 12px;
  padding: 12px;
  background: var(--color-bg-gray);
  border-radius: var(--radius-md);
}

.requirements-title {
  font-size: 12px;
  color: var(--color-text-secondary);
  margin-bottom: 8px;
}

.requirements-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 4px;
}

.requirements-list li {
  font-size: 12px;
  color: var(--color-text-light);
  position: relative;
  padding-left: 16px;
}

.requirements-list li::before {
  content: '';
  position: absolute;
  left: 0;
  top: 50%;
  transform: translateY(-50%);
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--color-border);
}

.requirements-list li.active {
  color: var(--color-success);
}

.requirements-list li.active::before {
  background: var(--color-success);
}

.code-input-wrapper {
  display: flex;
  gap: 12px;
}

.send-code-btn {
  flex-shrink: 0;
  min-width: 120px;
  border-radius: var(--radius-md) !important;
}

.code-hint {
  margin-top: 8px;
  font-size: 12px;
  color: var(--color-text-secondary);
}

.form-actions {
  display: flex;
  gap: 12px;
  justify-content: flex-end;
}
</style>
