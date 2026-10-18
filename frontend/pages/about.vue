<script setup lang="ts">
/**
 * pages/about.vue - 关于我们页
 *
 * 结构：
 * - 面包屑：首页 > 关于我们
 * - Hero：品牌标识（PanziLogo v4 紫罗兰渐变）+ 站名 + 定位 + 特色标签
 * - 数据概览条带（工具数 / 类目数 / 免费）
 * - 工具类目：5 个分类卡片，直达分类页（静态种子数据，构建时必定输出内链）
 * - 我们的特色：4 列卡片
 * - 联系我们：邮箱 + 意见反馈入口
 */

import { getStaticToolList } from '~/utils/toolMeta'

useHead({
  titleTemplate: null,
  title: '关于我们 | 盘子工具站',
  meta: [
    {
      name: 'description',
      content: '盘子工具站是面向中文用户的免费在线工具聚合站，提供开发者工具、图片处理、文本处理、财务计算、单位换算五大类 60 余款工具，所有工具免登录、打开即用，本页介绍站点特色与联系方式。'
    },
    {
      name: 'keywords',
      content: '盘子工具站,关于我们,在线工具站介绍,开发者工具,图片工具,文本工具,财务工具,换算工具'
    },
    {
      property: 'og:title',
      content: '关于我们 | 盘子工具站'
    },
    {
      property: 'og:description',
      content: '盘子工具站是面向中文用户的免费在线工具聚合站，提供开发者工具、图片处理、文本处理、财务计算、单位换算五大类 60 余款工具，所有工具免登录、打开即用，本页介绍站点特色与联系方式。'
    }
  ]
})

// SSR 获取工具总数（用于统计展示，接口失败时回退静态值）
const { data: toolTotal } = await useAsyncData<number>(
  'about-tool-total',
  async () => {
    const config = useRuntimeConfig()
    const baseURL = import.meta.server
      ? (config.apiBase as string)
      : (config.public.apiBase as string)
    try {
      const res = await $fetch<{ code: number; data: { total: number } }>(
        '/api/v1/tools',
        { baseURL, params: { size: 1 } },
      )
      return res.code === 0 ? res.data?.total || 0 : 0
    } catch {
      return 0
    }
  },
  { default: () => 65 },
)

// 类目入口：基于静态种子数据，与接口是否可用无关
const CATEGORY_META = [
  { key: 'developer', label: '开发者工具', desc: 'JSON、正则、Base64、编码转换' },
  { key: 'image', label: '图片工具', desc: '压缩、裁剪、格式转换、证件照' },
  { key: 'text', label: '文本工具', desc: '排版、去重、计数、特殊符号' },
  { key: 'finance', label: '财务工具', desc: '个税、税额、大写、贷款计算' },
  { key: 'convert', label: '换算工具', desc: '单位、进制、坐标、时间换算' },
] as const

const categoryCards = computed(() => {
  const counted: Record<string, number> = {}
  for (const t of getStaticToolList()) {
    counted[t.category] = (counted[t.category] || 0) + 1
  }
  return CATEGORY_META.map((c) => ({
    ...c,
    count: counted[c.key] || 0,
    to: `/category/${c.key}`,
  }))
})

const toolCount = computed(() => toolTotal.value || 65)

const FEATURES = [
  {
    title: '即开即用',
    desc: '无需安装、无需注册，浏览器打开就能用，用完即走',
    icon: 'zap',
  },
  {
    title: '隐私安全',
    desc: '图片与文本均在本地浏览器处理，不上传服务器',
    icon: 'shield',
  },
  {
    title: '快速查找',
    desc: '分类清晰、支持搜索与标签筛选，一步定位所需工具',
    icon: 'search',
  },
  {
    title: '持续更新',
    desc: '工具数量持续增长，需求反馈会被优先排进迭代',
    icon: 'refresh',
  },
]
</script>

<template>
  <div class="pz-about">
    <!-- ============ 面包屑 ============ -->
    <nav aria-label="面包屑" class="pz-about-crumb">
      <NuxtLink to="/" class="pz-about-crumb__link">首页</NuxtLink>
      <span class="pz-about-crumb__sep" aria-hidden="true">/</span>
      <span class="pz-about-crumb__current">关于我们</span>
    </nav>

    <!-- ============ Hero：品牌标识 + 站名 + 定位 ============ -->
    <section class="pz-about-hero">
      <div class="pz-about-hero__mark">
        <PanziLogo :size="64" />
      </div>
      <h1 class="pz-about-hero__title">关于 盘子工具站</h1>
      <p class="pz-about-hero__tagline">
        盘子生态下的在线工具站 · 免登录、打开即用
      </p>
      <ul class="pz-about-chips">
        <li>免登录无广告</li>
        <li>本地处理不上传</li>
        <li>永久免费</li>
      </ul>
      <p class="pz-about-hero__desc">
        盘子工具站致力于为中文用户提供顺手的在线工具集合。目前已在开发者工具、图片处理、文本处理、财务计算、单位换算五大方向上线
        60 余款工具，覆盖 JSON 格式化、正则测试、时间戳转换、图片压缩裁剪、证件照制作、个人所得税计算、人民币大写转换、长度面积换算、地理坐标转换等高频场景。
      </p>
    </section>

    <!-- ============ 数据概览 ============ -->
    <div class="pz-about-stats">
      <div class="pz-about-stat">
        <span class="pz-about-stat__num">{{ toolCount }}+</span>
        <span class="pz-about-stat__label">在线工具</span>
      </div>
      <div class="pz-about-stat">
        <span class="pz-about-stat__num">5</span>
        <span class="pz-about-stat__label">工具类目</span>
      </div>
      <div class="pz-about-stat">
        <span class="pz-about-stat__num">100%</span>
        <span class="pz-about-stat__label">免费使用</span>
      </div>
    </div>

    <!-- ============ 工具类目 ============ -->
    <section class="pz-about-section">
      <h2 class="pz-about-section__title">工具类目</h2>
      <p class="pz-about-section__sub">按方向浏览全部工具，点击进入对应类目页</p>
      <div class="pz-about-cats">
        <NuxtLink
          v-for="card in categoryCards"
          :key="card.key"
          :to="card.to"
          class="pz-about-cat"
        >
          <div class="pz-about-cat__head">
            <span class="pz-about-cat__name">{{ card.label }}</span>
            <span class="pz-about-cat__count">{{ card.count }}</span>
          </div>
          <p class="pz-about-cat__desc">{{ card.desc }}</p>
        </NuxtLink>
      </div>
    </section>

    <!-- ============ 我们的特色 ============ -->
    <section class="pz-about-section">
      <h2 class="pz-about-section__title">我们的特色</h2>
      <div class="pz-about-features">
        <article v-for="f in FEATURES" :key="f.title" class="pz-about-feature">
          <span class="pz-about-feature__icon" aria-hidden="true">
            <svg
              v-if="f.icon === 'zap'"
              width="22" height="22" viewBox="0 0 24 24" fill="none"
              stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
            >
              <polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2" />
            </svg>
            <svg
              v-else-if="f.icon === 'shield'"
              width="22" height="22" viewBox="0 0 24 24" fill="none"
              stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
            >
              <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
            </svg>
            <svg
              v-else-if="f.icon === 'search'"
              width="22" height="22" viewBox="0 0 24 24" fill="none"
              stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
            >
              <circle cx="11" cy="11" r="8" />
              <path d="m21 21-4.3-4.3" />
            </svg>
            <svg
              v-else
              width="22" height="22" viewBox="0 0 24 24" fill="none"
              stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
            >
              <path d="M21 12a9 9 0 1 1-3-6.7L21 8" />
              <path d="M21 3v5h-5" />
            </svg>
          </span>
          <h3 class="pz-about-feature__title">{{ f.title }}</h3>
          <p class="pz-about-feature__desc">{{ f.desc }}</p>
        </article>
      </div>
    </section>

    <!-- ============ 联系我们 ============ -->
    <section class="pz-about-section">
      <h2 class="pz-about-section__title">联系我们</h2>
      <div class="pz-about-contact">
        <div class="pz-about-contact__row">
          <span class="pz-about-contact__icon" aria-hidden="true">
            <svg
              width="18" height="18" viewBox="0 0 24 24" fill="none"
              stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
            >
              <rect width="20" height="16" x="2" y="4" rx="2" />
              <path d="m22 7-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 7" />
            </svg>
          </span>
          <div class="min-w-0">
            <span class="pz-about-contact__label">邮箱</span>
            <a href="mailto:ly124596@qq.com" class="pz-about-contact__value">
              ly124596@qq.com
            </a>
          </div>
        </div>
        <div class="pz-about-contact__row">
          <span class="pz-about-contact__icon" aria-hidden="true">
            <svg
              width="18" height="18" viewBox="0 0 24 24" fill="none"
              stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
            >
              <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z" />
            </svg>
          </span>
          <div class="min-w-0">
            <span class="pz-about-contact__label">工具建议与问题反馈</span>
            <NuxtLink to="/feedback" class="pz-about-contact__value">
              前往意见反馈页提交
            </NuxtLink>
          </div>
        </div>
      </div>
      <p class="pz-about-footer">
        查看我们的
        <NuxtLink to="/privacy" class="pz-about-link">隐私政策</NuxtLink>
        ，或直接
        <NuxtLink to="/" class="pz-about-link">回到首页使用工具</NuxtLink>
        。
      </p>
    </section>
  </div>
</template>

<style scoped>
/* ===== 面包屑 ===== */
.pz-about-crumb {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  margin-bottom: 2rem;
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-sm);
}

.pz-about-crumb__link {
  color: var(--pz-color-text-secondary);
  text-decoration: none;
}

.pz-about-crumb__link:hover {
  color: var(--pz-color-primary);
}

.pz-about-crumb__sep {
  color: var(--pz-color-text-tertiary);
}

.pz-about-crumb__current {
  color: var(--pz-color-text-primary);
  font-weight: var(--pz-weight-semibold);
}

/* ===== Hero ===== */
.pz-about-hero {
  padding: 2.5rem 1.5rem 2.75rem;
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-lg);
  background: linear-gradient(180deg, var(--pz-color-primary-lightest), var(--pz-color-bg));
  text-align: center;
}

.pz-about-hero__mark {
  width: 96px;
  height: 96px;
  margin: 0 auto 1.25rem;
  display: flex;
  align-items: center;
  justify-content: center;
  background-color: var(--pz-color-bg);
  border: 1px solid var(--pz-color-primary-border);
  border-radius: 24px;
}

.pz-about-hero__title {
  font-family: var(--pz-font-display);
  font-size: var(--pz-text-3xl);
  font-weight: var(--pz-weight-bold);
  color: var(--pz-color-text-primary);
  margin: 0;
  line-height: 1.25;
}

.pz-about-hero__tagline {
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-base);
  color: var(--pz-color-primary);
  margin: 0.75rem 0 0;
}

.pz-about-chips {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 0.5rem;
  list-style: none;
  margin: 1.25rem 0 0;
  padding: 0;
}

.pz-about-chips li {
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-xs);
  color: var(--pz-color-text-secondary);
  padding: 0.25rem 0.75rem;
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-full);
  background-color: var(--pz-color-bg);
}

.pz-about-hero__desc {
  max-width: 46rem;
  margin: 1.5rem auto 0;
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-sm);
  color: var(--pz-color-text-secondary);
  line-height: 1.8;
  text-align: left;
}

.pz-about-section__title {
  font-family: var(--pz-font-display);
  font-size: var(--pz-text-xl);
  font-weight: var(--pz-weight-semibold);
  color: var(--pz-color-text-primary);
  margin: 0;
  line-height: 1.4;
}

/* ===== 数据概览（Hero 下方横向条带） ===== */
.pz-about-stats {
  margin-top: 1.25rem;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-lg);
  background-color: var(--pz-color-bg-secondary);
  overflow: hidden;
}

.pz-about-stat {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 0.25rem;
  padding: 1.125rem 1rem;
}

.pz-about-stat + .pz-about-stat {
  border-left: 1px solid var(--pz-color-border);
}

.pz-about-stat__num {
  font-family: var(--pz-font-display);
  font-size: var(--pz-text-2xl);
  font-weight: var(--pz-weight-bold);
  color: var(--pz-color-primary);
  font-variant-numeric: tabular-nums;
}

.pz-about-stat__label {
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-sm);
  color: var(--pz-color-text-secondary);
}

/* ===== 通用区块 ===== */
.pz-about-section {
  padding: 2.5rem 0 0;
}

.pz-about-section__sub {
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-sm);
  color: var(--pz-color-text-tertiary);
  margin: 0.5rem 0 1.25rem;
}

/* ===== 类目卡片 ===== */
.pz-about-cats {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(190px, 1fr));
  gap: 1rem;
}

.pz-about-cat {
  display: block;
  padding: 1rem 1.125rem;
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-lg);
  background-color: var(--pz-color-bg);
  text-decoration: none;
  transition: border-color 0.15s ease, transform 0.15s ease, background-color 0.15s ease;
}

.pz-about-cat:hover {
  border-color: var(--pz-color-primary-border);
  background-color: var(--pz-color-primary-lightest);
  transform: translateY(-2px);
}

.pz-about-cat__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 0.5rem;
}

.pz-about-cat__name {
  font-family: var(--pz-font-display);
  font-size: var(--pz-text-base);
  font-weight: var(--pz-weight-semibold);
  color: var(--pz-color-text-primary);
}

.pz-about-cat__count {
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-xs);
  color: var(--pz-color-primary);
  font-variant-numeric: tabular-nums;
}

.pz-about-cat__desc {
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-xs);
  color: var(--pz-color-text-secondary);
  line-height: 1.7;
  margin: 0.375rem 0 0;
}

/* ===== 特色卡片 ===== */
.pz-about-features {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 1rem;
}

.pz-about-feature {
  padding: 1.25rem;
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-lg);
  background-color: var(--pz-color-bg);
  transition: border-color 0.15s ease, transform 0.15s ease;
}

.pz-about-feature:hover {
  border-color: var(--pz-color-primary-border);
  transform: translateY(-2px);
}

.pz-about-feature__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  border-radius: var(--pz-radius-md);
  background-color: var(--pz-color-primary-light);
  color: var(--pz-color-primary);
}

.pz-about-feature__title {
  font-family: var(--pz-font-display);
  font-size: var(--pz-text-base);
  font-weight: var(--pz-weight-semibold);
  color: var(--pz-color-text-primary);
  margin: 0.875rem 0 0;
}

.pz-about-feature__desc {
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-sm);
  color: var(--pz-color-text-secondary);
  line-height: 1.75;
  margin: 0.375rem 0 0;
}

/* ===== 联系方式 ===== */
.pz-about-contact {
  margin-top: 1.25rem;
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-lg);
  background-color: var(--pz-color-bg);
  overflow: hidden;
}

.pz-about-contact__row {
  display: flex;
  align-items: flex-start;
  gap: 0.75rem;
  padding: 1rem 1.25rem;
}

.pz-about-contact__row + .pz-about-contact__row {
  border-top: 1px solid var(--pz-color-border);
}

.pz-about-contact__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  flex-shrink: 0;
  border-radius: var(--pz-radius-md);
  background-color: var(--pz-color-primary-light);
  color: var(--pz-color-primary);
}

.pz-about-contact__label {
  display: block;
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-xs);
  color: var(--pz-color-text-tertiary);
}

.pz-about-contact__value {
  display: inline-block;
  margin-top: 0.125rem;
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-sm);
  color: var(--pz-color-text-primary);
  text-decoration: none;
  word-break: break-all;
}

a.pz-about-contact__value:hover {
  color: var(--pz-color-primary);
}

.pz-about-footer {
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-sm);
  color: var(--pz-color-text-secondary);
  margin: 1.25rem 0 0;
  line-height: 1.8;
}

.pz-about-link {
  color: var(--pz-color-primary);
  font-weight: var(--pz-weight-semibold);
  text-decoration: none;
  text-underline-offset: 4px;
}

.pz-about-link:hover {
  text-decoration: underline;
}
</style>
