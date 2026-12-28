<script setup lang="ts">
import { ref, reactive, computed } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { UserOutlined, LockOutlined, MailOutlined, SafetyOutlined } from '@ant-design/icons-vue'
import AuthLayout from '@/components/layout/AuthLayout.vue'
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
  if (level <= 2) return { text: '弱', color: 'var(--color-error)' }
  if (level <= 3) return { text: '中等', color: '#986517' }
  return { text: '强', color: 'var(--color-success)' }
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
</script>

<template>
  <AuthLayout title="创建账号" description="验证邮箱并设置用于登录的账号和密码。">
    <a-form
      ref="formRef"
      :model="formState"
      :rules="rules"
      layout="vertical"
      @finish="handleRegister"
    >
      <a-form-item name="userAccount" label="账号">
        <a-input
          v-model:value="formState.userAccount"
          autocomplete="username"
          placeholder="请输入账号（至少4个字符）"
          size="large"
          :maxlength="50"
        >
          <template #prefix>
            <UserOutlined aria-hidden="true" />
          </template>
        </a-input>
      </a-form-item>

      <a-form-item name="email" label="邮箱">
        <div class="code-input-wrapper">
          <a-input
            v-model:value="formState.email"
            type="email"
            autocomplete="email"
            placeholder="请输入邮箱"
            size="large"
            :maxlength="100"
          >
            <template #prefix>
              <MailOutlined aria-hidden="true" />
            </template>
          </a-input>
          <a-button
            size="large"
            :loading="sendCodeLoading"
            :disabled="countdown > 0"
            @click="handleSendCode"
          >
            {{ countdown > 0 ? `${countdown}s后重试` : '获取验证码' }}
          </a-button>
        </div>
      </a-form-item>

      <a-form-item name="code" label="验证码">
        <a-input
          v-model:value="formState.code"
          inputmode="numeric" autocomplete="one-time-code"
          placeholder="请输入6位验证码"
          size="large"
          :maxlength="6"
        >
          <template #prefix>
            <SafetyOutlined aria-hidden="true" />
          </template>
        </a-input>
      </a-form-item>

      <a-form-item name="userPassword" label="密码">
        <a-input-password
          v-model:value="formState.userPassword"
          autocomplete="new-password"
          placeholder="请输入密码"
          size="large"
          :maxlength="32"
        >
          <template #prefix>
            <LockOutlined aria-hidden="true" />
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
          <p class="hint-title">密码要求（至少满足 3 项）</p>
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
          autocomplete="new-password"
          placeholder="请再次输入密码"
          size="large"
          :maxlength="32"
        >
          <template #prefix>
            <LockOutlined aria-hidden="true" />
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
          class="auth-submit"
        >
          注册
        </a-button>
      </a-form-item>
    </a-form>

    <template #footer>
      <span>已有账号？</span>
      <RouterLink to="/login">返回登录</RouterLink>
    </template>
  </AuthLayout>
</template>
