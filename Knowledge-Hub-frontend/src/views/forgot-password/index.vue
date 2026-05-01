<script setup lang="ts">
import { ref, reactive, computed, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import type { FormInstance } from 'ant-design-vue'
import * as userApi from '@/api'
import type { ForgetPasswordRequest } from '@/types'
import { isPasswordStrongEnough } from '@/utils/helpers'

const router = useRouter()

const loading = ref(false)
const sendCodeLoading = ref(false)
const countdown = ref(0)
let countdownTimer: ReturnType<typeof setInterval> | null = null

const formRef = ref<FormInstance>()

const formState = reactive<ForgetPasswordRequest>({
  email: '',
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
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入有效的邮箱地址', trigger: 'blur' }
  ],
  code: [
    { required: true, message: '请输入验证码', trigger: 'blur' },
    { len: 6, message: '验证码为6位数字', trigger: 'blur' }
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
  ]
}

function startCountdown() {
  countdown.value = 60
  countdownTimer = setInterval(() => {
    countdown.value--
    if (countdown.value <= 0 && countdownTimer) {
      clearInterval(countdownTimer)
      countdownTimer = null
    }
  }, 1000)
}

async function handleSendCode() {
  if (!formState.email) {
    message.warning('请先输入邮箱')
    return
  }

  try {
    await formRef.value?.validateFields(['email'])
  } catch {
    return
  }

  sendCodeLoading.value = true
  try {
    await userApi.sendCode({
      email: formState.email,
      type: 'forgetPassword'
    })
    message.success('验证码已发送，请查收邮件')
    startCountdown()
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
    await userApi.forgetPassword(formState)
    message.success('密码重置成功，请重新登录')
    setTimeout(() => {
      router.replace('/login')
    }, 1000)
  } catch (error: unknown) {
    message.error(error instanceof Error ? error.message : '重置失败')
  } finally {
    loading.value = false
  }
}

function goToLogin() {
  router.push('/login')
}

onUnmounted(() => {
  if (countdownTimer) {
    clearInterval(countdownTimer)
  }
})
</script>

<template>
  <div class="forgot-page">
    <div class="forgot-container">
      <div class="forgot-card">
        <div class="forgot-header">
          <div class="logo" @click="router.push('/')">
            <div class="logo-icon">知</div>
            <span class="logo-text">知学</span>
          </div>
          <h1 class="forgot-title">找回密码</h1>
          <p class="forgot-subtitle">通过绑定邮箱验证身份并重置密码</p>
        </div>

        <a-form
          ref="formRef"
          :model="formState"
          :rules="rules"
          layout="vertical"
          @finish="handleSubmit"
          class="forgot-form"
        >
          <a-form-item name="email" label="邮箱">
            <div class="code-input-wrapper">
              <a-input
                v-model:value="formState.email"
                placeholder="请输入绑定邮箱"
                size="large"
                :maxlength="100"
              >
                <template #prefix>
                  <MailOutlined style="color: #8A919C" />
                </template>
              </a-input>
              <a-button
                size="large"
                :loading="sendCodeLoading"
                :disabled="countdown > 0"
                @click="handleSendCode"
                class="send-code-btn"
              >
                {{ countdown > 0 ? `${countdown}s后重试` : '获取验证码' }}
              </a-button>
            </div>
          </a-form-item>

          <a-form-item name="code" label="验证码">
            <a-input
              v-model:value="formState.code"
              placeholder="请输入6位验证码"
              size="large"
              :maxlength="6"
            >
              <template #prefix>
                <SafetyOutlined style="color: #8A919C" />
              </template>
            </a-input>
          </a-form-item>

          <a-form-item name="newPassword" label="新密码">
            <a-input-password
              v-model:value="formState.newPassword"
              placeholder="请输入新密码"
              size="large"
              :maxlength="32"
            >
              <template #prefix>
                <LockOutlined style="color: #8A919C" />
              </template>
            </a-input-password>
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
            <div class="password-hints">
              <p class="hint-title">密码要求（至少满足3种）：</p>
              <ul class="hint-list">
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
              size="large"
              :maxlength="32"
            >
              <template #prefix>
                <LockOutlined style="color: #8A919C" />
              </template>
            </a-input-password>
          </a-form-item>

          <a-form-item>
            <a-button
              type="primary"
              html-type="submit"
              size="large"
              block
              :loading="loading"
              class="forgot-btn"
            >
              重置密码
            </a-button>
          </a-form-item>
        </a-form>

        <div class="forgot-footer">
          <span class="footer-text">想起密码了？</span>
          <a @click="goToLogin" class="login-link">立即登录</a>
        </div>
      </div>

      <div class="forgot-decoration">
        <div class="decoration-content">
          <h2>安全验证</h2>
          <p>验证码仅发送至账号绑定邮箱</p>
          <div class="security-steps">
            <div class="step-item">
              <div class="step-icon">1</div>
              <div class="step-text">验证邮箱</div>
            </div>
            <div class="step-item">
              <div class="step-icon">2</div>
              <div class="step-text">设置新密码</div>
            </div>
            <div class="step-item">
              <div class="step-icon">3</div>
              <div class="step-text">重新登录</div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script lang="ts">
import { LockOutlined, MailOutlined, SafetyOutlined } from '@ant-design/icons-vue'

export default {
  components: {
    LockOutlined,
    MailOutlined,
    SafetyOutlined
  }
}
</script>

<style scoped>
.forgot-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #f5f7fa 0%, #e4e8f0 100%);
  padding: 20px;
}

.forgot-container {
  display: flex;
  width: 100%;
  max-width: 960px;
  background: var(--color-bg-white);
  border-radius: 16px;
  box-shadow: var(--shadow-lg);
  overflow: hidden;
  min-height: 600px;
}

.forgot-card {
  flex: 1;
  padding: 48px 40px;
  max-width: 480px;
}

.forgot-header {
  text-align: center;
  margin-bottom: 32px;
}

.logo {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 24px;
  cursor: pointer;
}

.logo-icon {
  width: 44px;
  height: 44px;
  background: linear-gradient(135deg, var(--color-primary) 0%, var(--color-secondary) 100%);
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: white;
  font-weight: 700;
  font-size: 22px;
}

.logo-text {
  font-size: 24px;
  font-weight: 700;
  color: var(--color-text-primary);
  letter-spacing: 4px;
}

.forgot-title {
  font-size: 28px;
  font-weight: 600;
  color: var(--color-text-primary);
  margin-bottom: 8px;
}

.forgot-subtitle {
  font-size: 14px;
  color: var(--color-text-secondary);
}

.forgot-form {
  margin-bottom: 16px;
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

.password-hints {
  margin-top: 12px;
  padding: 12px;
  background: var(--color-bg-gray);
  border-radius: var(--radius-md);
}

.hint-title {
  font-size: 12px;
  color: var(--color-text-secondary);
  margin-bottom: 8px;
}

.hint-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 4px;
}

.hint-list li {
  font-size: 12px;
  color: var(--color-text-light);
  position: relative;
  padding-left: 16px;
}

.hint-list li::before {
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

.hint-list li.active {
  color: var(--color-success);
}

.hint-list li.active::before {
  background: var(--color-success);
}

.forgot-btn {
  height: 48px;
  font-size: 16px;
  font-weight: 500;
  border-radius: var(--radius-pill) !important;
  box-shadow: var(--shadow-primary);
}

.forgot-footer {
  text-align: center;
  margin-top: 24px;
}

.footer-text {
  color: var(--color-text-secondary);
}

.login-link {
  color: var(--color-primary);
  font-weight: 500;
  margin-left: 4px;
  cursor: pointer;
}

.login-link:hover {
  text-decoration: underline;
}

.forgot-decoration {
  flex: 1;
  background: linear-gradient(135deg, var(--color-secondary) 0%, var(--color-primary) 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px;
  color: white;
}

.decoration-content {
  text-align: center;
}

.decoration-content h2 {
  font-size: 32px;
  font-weight: 600;
  margin-bottom: 12px;
}

.decoration-content p {
  font-size: 16px;
  opacity: 0.9;
  margin-bottom: 48px;
}

.security-steps {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.step-item {
  display: flex;
  align-items: center;
  gap: 16px;
}

.step-icon {
  width: 40px;
  height: 40px;
  background: rgba(255, 255, 255, 0.2);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 600;
  font-size: 16px;
}

.step-text {
  font-size: 16px;
  font-weight: 500;
}

@media (max-width: 768px) {
  .forgot-decoration {
    display: none;
  }

  .forgot-card {
    padding: 32px 24px;
  }
}
</style>
