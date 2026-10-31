<script setup lang="ts">
/**
 * app.vue - Nuxt 根组件
 *
 * 客户端初始化：
 * - detectDevice() 同步 isMobile 响应式状态供组件使用
 * - 路由重定向与 resize 监听由 plugins/device-detect.client.ts 负责
 */

if (import.meta.client) {
  const { detectDevice } = useDevice()
  detectDevice()

  // 页面浏览（PV）上报：首屏一次，此后每次路由切换上报（同一路径本会话内去重）
  const { reportPageView } = useAnalytics()
  const route = useRoute()
  onMounted(() => reportPageView(route.fullPath))
  watch(() => route.fullPath, (path) => reportPageView(path))
}
</script>

<template>
  <NuxtLayout>
    <NuxtPage />
  </NuxtLayout>
</template>