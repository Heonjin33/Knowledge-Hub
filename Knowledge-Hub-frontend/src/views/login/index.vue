<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { RouterLink, useRouter, useRoute } from 'vue-router'
import { UserOutlined, LockOutlined, MailOutlined, SafetyOutlined } from '@ant-design/icons-vue'
import AuthLayout from '@/components/layout/AuthLayout.vue'
import { message } from 'ant-design-vue'
import type { FormInstance } from 'ant-design-vue'
import { useUserStore } from '@/stores'
import * as userApi from '@/api'
import type { AccountLoginRequest, EmailLoginRequest } from '@/types'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

onMounted(() => {
  if (route.query.autoFill === 'true' && route.query.account) {
    accountFormState.userAccount = route.query.account as string
    accountFormState.userPassword = route.query.password as string
  }
})

const activeTab = ref('account')
const loading = ref(false)
const sendCodeLoading = ref(false)
const countdown = ref(0)
let countdownTimer: ReturnType<typeof setInterval> | null = null

const accountFormRef = ref<FormInstance>()
const emailFormRef = ref<FormInstance>()

const accountFormState = reactive<AccountLoginRequest>({
  userAccount: '',
  userPassword: ''
})

const emailFormState = reactive<EmailLoginRequest>({
  email: '',
  code: ''
})

const accountRules = {
  userAccount: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    { min: 4, message: '账号至少4个字符', trigger: 'blur' }
  ],
  userPassword: [
    { required: true, message: '请输入密码', trigger: 'blur' }
  ]
}

const emailRules = {
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入有效的邮箱地址', trigger: 'blur' }
  ],
  code: [
    { required: true, message: '请输入验证码', trigger: 'blur' },
    { len: 6, message: '验证码为6位数字', trigger: 'blur' }
  ]
}

async function handleAccountLogin() {
  try {
    await accountFormRef.value?.validate()
  } catch {
    return
  }

  loading.value = true
  try {
    const res = await userApi.loginByAccount(accountFormState)
    userStore.handleLogin(res.data.data)
    message.success('登录成功')

    const redirect = (route.query.redirect as string) || '/'
    router.push(redirect)
  } catch (error: unknown) {
    message.error(error instanceof Error ? error.message : '登录失败')
  } finally {
    loading.value = false
  }
}

async function handleEmailLogin() {
  try {
    await emailFormRef.value?.validate()
  } catch {
    return
  }

  loading.value = true
  try {
    const res = await userApi.loginByEmail(emailFormState)
    userStore.handleLogin(res.data.data)
    message.success('登录成功')

    const redirect = (route.query.redirect as string) || '/'
    router.push(redirect)
  } catch (error: unknown) {
    message.error(error instanceof Error ? error.message : '登录失败')
  } finally {
    loading.value = false
  }
}

async function handleSendCode() {
  if (!emailFormState.email) {
    message.warning('请先输入邮箱')
    return
  }

  try {
    await emailFormRef.value?.validateFields(['email'])
  } catch {
    return
  }

  sendCodeLoading.value = true
  try {
    await userApi.sendCode({
      email: emailFormState.email,
      type: 'login'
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
</script>

<template>
  <AuthLayout title="登录知学" description="使用账号密码或邮箱验证码登录。">
    <a-tabs v-model:activeKey="activeTab">
      <a-tab-pane key="account" tab="账号密码">
        <a-form
          ref="accountFormRef"
          :model="accountFormState"
          :rules="accountRules"
          layout="vertical"
          @finish="handleAccountLogin"
        >
          <a-form-item name="userAccount" label="账号">
            <a-input
              v-model:value="accountFormState.userAccount"
              autocomplete="username"
              placeholder="请输入账号"
              size="large"
              :maxlength="50"
            >
              <template #prefix>
                <UserOutlined aria-hidden="true" />
              </template>
            </a-input>
          </a-form-item>

          <a-form-item name="userPassword" label="密码">
            <a-input-password
              v-model:value="accountFormState.userPassword"
              autocomplete="current-password"
              placeholder="请输入密码"
              size="large"
              :maxlength="32"
            >
              <template #prefix>
                <LockOutlined aria-hidden="true" />
              </template>
            </a-input-password>
          </a-form-item>

          <div class="auth-action-row">
            <RouterLink to="/forgot-password" class="auth-text-link">忘记密码</RouterLink>
          </div>

          <a-form-item>
            <a-button
              type="primary"
              html-type="submit"
              size="large"
              block
              :loading="loading"
              class="auth-submit"
            >
              登录
            </a-button>
          </a-form-item>
        </a-form>
      </a-tab-pane>

      <a-tab-pane key="email" tab="邮箱验证码">
        <a-form
          ref="emailFormRef"
          :model="emailFormState"
          :rules="emailRules"
          layout="vertical"
          @finish="handleEmailLogin"
        >
          <a-form-item name="email" label="邮箱">
            <a-input
              v-model:value="emailFormState.email"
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
          </a-form-item>

          <a-form-item name="code" label="验证码">
            <div class="code-input-wrapper">
              <a-input
                v-model:value="emailFormState.code"
                inputmode="numeric" autocomplete="one-time-code"
                placeholder="请输入验证码"
                size="large"
                :maxlength="6"
              >
                <template #prefix>
                  <SafetyOutlined aria-hidden="true" />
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

          <a-form-item>
            <a-button
              type="primary"
              html-type="submit"
              size="large"
              block
              :loading="loading"
              class="auth-submit"
            >
              登录
            </a-button>
          </a-form-item>
        </a-form>
      </a-tab-pane>
    </a-tabs>

    <template #footer>
      <span>还没有账号？</span>
      <RouterLink to="/register">创建账号</RouterLink>
    </template>
  </AuthLayout>
</template>
