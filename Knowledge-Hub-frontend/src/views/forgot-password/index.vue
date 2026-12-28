<script setup lang="ts">
import { ref, reactive, computed, onUnmounted } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { LockOutlined, MailOutlined, SafetyOutlined } from '@ant-design/icons-vue'
import AuthLayout from '@/components/layout/AuthLayout.vue'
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
  if (level <= 2) return { text: '弱', color: 'var(--color-error)' }
  if (level <= 3) return { text: '中等', color: '#986517' }
  return { text: '强', color: 'var(--color-success)' }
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

onUnmounted(() => {
  if (countdownTimer) {
    clearInterval(countdownTimer)
  }
})
</script>

<template>
  <AuthLayout title="找回密码" description="使用账号绑定的邮箱接收验证码并设置新密码。">
    <a-form
      ref="formRef"
      :model="formState"
      :rules="rules"
      layout="vertical"
      @finish="handleSubmit"
    >
      <a-form-item name="email" label="邮箱">
        <div class="code-input-wrapper">
          <a-input
            v-model:value="formState.email"
            type="email"
            autocomplete="email"
            placeholder="请输入绑定邮箱"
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

      <a-form-item name="newPassword" label="新密码">
        <a-input-password
          v-model:value="formState.newPassword"
          autocomplete="new-password"
          placeholder="请输入新密码"
          size="large"
          :maxlength="32"
        >
          <template #prefix>
            <LockOutlined aria-hidden="true" />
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

      <a-form-item name="confirmNewPassword" label="确认新密码">
        <a-input-password
          v-model:value="formState.confirmNewPassword"
          autocomplete="new-password"
          placeholder="请再次输入新密码"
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
          重置密码
        </a-button>
      </a-form-item>
    </a-form>

    <template #footer>
      <span>想起密码了？</span>
      <RouterLink to="/login">返回登录</RouterLink>
    </template>
  </AuthLayout>
</template>
