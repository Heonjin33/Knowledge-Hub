<script setup lang="ts">
import { RouterView } from 'vue-router'
import zhCN from 'ant-design-vue/es/locale/zh_CN'

const theme = {
  token: {
    colorPrimary: '#404981',
    colorLink: '#404981',
    colorText: '#22242b',
    colorTextSecondary: '#515563',
    colorTextTertiary: '#626773',
    colorBorder: '#d9dbe2',
    colorBorderSecondary: '#e6e7ec',
    colorBgLayout: '#f8f8fa',
    colorBgContainer: '#ffffff',
    colorError: '#b13e43',
    colorSuccess: '#306c56',
    colorWarning: '#986517',
    borderRadius: 8,
    fontFamily: 'var(--font-family)',
    controlHeight: 36,
    controlHeightLG: 44,
  },
  components: {
    Button: {
      controlTmpOutline: 'transparent',
      controlOutline: 'transparent',
      colorErrorOutline: 'transparent',
    },
  },
}
</script>

<template>
  <a-config-provider :locale="zhCN" :theme="theme" :auto-insert-space-in-button="false">
    <RouterView />
  </a-config-provider>
</template>
