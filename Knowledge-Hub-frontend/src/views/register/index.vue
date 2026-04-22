<script setup lang="ts">
import { ref, reactive, computed } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import type { FormInstance } from 'ant-design-vue'
import * as userApi from '@/api'
import type { RegisterRequest } from '@/types'
import { isPasswordStrongEnough } from '@/utils/helpers'

const router = useRouter()

const loading = ref(false)
const sendCodeLoading = ref(false)
const countdown = ref(0)
let countdownTimer: ReturnType<typeof setInterval> | null = null

const formRef = ref<FormInstance>()

const formState = reactive<RegisterRequest>({
  userAccount: '',
  userPassword: '',
  checkPassword: '',
  email: '',
  code: ''
})

const passwordStrength = computed(() => {
  let s = 0
  if (formState.userPassword.length >= 6) s++
  if (/[0-9]/.test(formState.userPassword)) s++
  if (/[A-Z]/.test(formState.userPassword)) s++
  if (/[a-z]/.test(formState.userPassword)) s++
  if (/[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>\/?]/.test(formState.userPassword)) s++
  return s
})

const strengthLabel = computed(() => {
  const level = passwordStrength.value
  if (level <= 2) return { text: '弱', color: '#FF4D4F' }
  if (level <= 3) return { text: '中等', color: '#FAAD14' }
  return { text: '强', color: '#52C41A' }
})

const strengthPercent = computed(() => {
  return (passwordStrength.value / 5) * 100
})

const passwordChecks = computed(() => ({
  hasLength: formState.userPassword.length >= 6,
  hasNumber: /[0-9]/.test(formState.userPassword),
  hasUppercase: /[A-Z]/.test(formState.userPassword),
  hasLowercase: /[a-z]/.test(formState.userPassword),
  hasSpecial: /[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>\/?]/.test(formState.userPassword)
}))

const validatePasswordMatch = (_rule: unknown, value: string) => {
  if (value !== formState.userPassword) {
    return Promise.reject('两次输入的密码不一致')
  }
  return Promise.resolve()
}

const rules = {
  userAccount: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    { min: 4, message: '账号至少4个字符', trigger: 'blur' }
  ],
  userPassword: [
    { required: true, message: '请输入密码', trigger: 'blur' },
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
  checkPassword: [
    { required: true, message: '请确认密码', trigger: 'blur' },
    { validator: validatePasswordMatch, trigger: 'blur' }
  ],
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入有效的邮箱地址', trigger: 'blur' }
  ],
  code: [
    { required: true, message: '请输入验证码', trigger: 'blur' },
    { len: 6, message: '验证码为6位数字', trigger: 'blur' }
  ]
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
      type: 'register'
    })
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

async function handleRegister() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  
  loading.value = true
  try {
    await userApi.register(formState)
    message.success('注册成功！')
    
    setTimeout(() => {
      router.replace({
        path: '/login',
        query: {
          autoFill: 'true',
          account: formState.userAccount
        }
      })
    }, 1000)
  } catch (error: unknown) {
    message.error(error instanceof Error ? error.message : '注册失败')
  } finally {
    loading.value = false
  }
}

function goToLogin() {
  router.push('/login')
}
</script>

<template>
  <div class="register-page">
    <div class="register-container">
      <div class="register-card">
        <div class="register-header">
          <div class="logo" @click="router.push('/')">
            <div class="logo-icon">知</div>
            <span class="logo-text">知学</span>
          </div>
          <h1 class="register-title">创建账号</h1>
          <p class="register-subtitle">加入知学，开启学习新旅程</p>
        </div>
        
        <a-form
          ref="formRef"
          :model="formState"
          :rules="rules"
          layout="vertical"
          @finish="handleRegister"
          class="register-form"
        >
          <a-form-item name="userAccount" label="账号">
            <a-input
              v-model:value="formState.userAccount"
              placeholder="请输入账号（至少4个字符）"
              size="large"
              :maxlength="50"
            >
              <template #prefix>
                <UserOutlined style="color: #8A919C" />
              </template>
            </a-input>
          </a-form-item>
          
          <a-form-item name="email" label="邮箱">
            <div class="code-input-wrapper">
              <a-input
                v-model:value="formState.email"
                placeholder="请输入邮箱"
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
          
          <a-form-item name="userPassword" label="密码">
            <a-input-password
              v-model:value="formState.userPassword"
              placeholder="请输入密码"
              size="large"
              :maxlength="32"
            >
              <template #prefix>
                <LockOutlined style="color: #8A919C" />
              </template>
            </a-input-password>
            <div v-if="formState.userPassword" class="password-strength">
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
          
          <a-form-item name="checkPassword" label="确认密码">
            <a-input-password
              v-model:value="formState.checkPassword"
              placeholder="请再次输入密码"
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
              class="register-btn"
            >
              注册
            </a-button>
          </a-form-item>
        </a-form>
        
        <div class="register-footer">
          <span class="footer-text">已有账号？</span>
          <a @click="goToLogin" class="login-link">立即登录</a>
        </div>
      </div>
      
      <div class="register-decoration">
        <div class="decoration-content">
          <h2>加入知学</h2>
          <p>探索无限知识，享受学习乐趣</p>
          <div class="features">
            <div class="feature-item">
              <div class="feature-icon">1</div>
              <div class="feature-text">注册账号</div>
            </div>
            <div class="feature-item">
              <div class="feature-icon">2</div>
              <div class="feature-text">完善信息</div>
            </div>
            <div class="feature-item">
              <div class="feature-icon">3</div>
              <div class="feature-text">开始学习</div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script lang="ts">
import { UserOutlined, LockOutlined, MailOutlined, SafetyOutlined } from '@ant-design/icons-vue'

export default {
  components: {
    UserOutlined,
    LockOutlined,
    MailOutlined,
    SafetyOutlined
  }
}
</script>

<style scoped>
.register-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #f5f7fa 0%, #e4e8f0 100%);
  padding: 20px;
}

.register-container {
  display: flex;
  width: 100%;
  max-width: 960px;
  background: var(--color-bg-white);
  border-radius: 16px;
  box-shadow: var(--shadow-lg);
  overflow: hidden;
  min-height: 600px;
}

.register-card {
  flex: 1;
  padding: 48px 40px;
  max-width: 480px;
}

.register-header {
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

.register-title {
  font-size: 28px;
  font-weight: 600;
  color: var(--color-text-primary);
  margin-bottom: 8px;
}

.register-subtitle {
  font-size: 14px;
  color: var(--color-text-secondary);
}

.register-form {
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

.register-btn {
  height: 48px;
  font-size: 16px;
  font-weight: 500;
  border-radius: var(--radius-pill) !important;
  box-shadow: var(--shadow-primary);
}

.register-footer {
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

.register-decoration {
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

.features {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.feature-item {
  display: flex;
  align-items: center;
  gap: 16px;
}

.feature-icon {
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

.feature-text {
  font-size: 16px;
  font-weight: 500;
}

@media (max-width: 768px) {
  .register-decoration {
    display: none;
  }
  
  .register-card {
    padding: 32px 24px;
  }
}
</style>
