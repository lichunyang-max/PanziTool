<script setup lang="ts">
/**
 * SiteVisitStats - 站点访问统计（今日 / 累计人次）
 *
 * 数据来源：GET /api/v1/stats/site（site_visitor_daily 表 PV 聚合）
 * 静态预渲染阶段无法访问后端 API，故客户端挂载后再请求实时数据。
 */
interface SiteStatsPayload {
  today_pv: number
  total_pv: number
}

const stats = ref<SiteStatsPayload | null>(null)

onMounted(async () => {
  const config = useRuntimeConfig()
  const baseURL = config.public.apiBase as string
  try {
    const res = await $fetch<{ code: number; data: SiteStatsPayload }>(
      '/api/v1/stats/site',
      { baseURL },
    )
    if (res.code === 0 && res.data) stats.value = res.data
  } catch {
    // 静默忽略：统计接口失败不影响页面
  }
})

function formatNum(value: number): string {
  return (value ?? 0).toLocaleString('zh-CN')
}
</script>

<template>
  <div v-if="stats" class="site-visit-stats" aria-label="站点访问统计">
    <span class="site-visit-stats__item">
      今日访问
      <strong class="site-visit-stats__num">{{ formatNum(stats.today_pv) }}</strong>
      人次
    </span>
    <span class="site-visit-stats__sep" aria-hidden="true">·</span>
    <span class="site-visit-stats__item">
      累计访问
      <strong class="site-visit-stats__num">{{ formatNum(stats.total_pv) }}</strong>
      人次
    </span>
  </div>
</template>

<style scoped>
.site-visit-stats {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  gap: 0.5rem;
  margin-top: 0.25rem;
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-xs);
  line-height: 1.5;
  color: var(--pz-color-text-tertiary);
}

.site-visit-stats__num {
  color: var(--pz-color-primary);
  font-weight: var(--pz-weight-semibold);
  font-variant-numeric: tabular-nums;
}

.site-visit-stats__sep {
  color: var(--pz-color-border-strong);
}
</style>
