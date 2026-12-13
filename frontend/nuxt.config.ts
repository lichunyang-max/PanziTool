// https://nuxt.com/docs/api/configuration/nuxt-config
import tailwindcss from '@tailwindcss/vite'
import { process } from 'std-env'

export default defineNuxtConfig({
  compatibilityDate: '2025-01-01',
  devtools: { enabled: true },

  // 开发环境：将构建目录重定向到临时目录（绕过沙箱写入限制）
  buildDir: process.env.NUXT_BUILD_DIR || '.nuxt',

  // SSR 模式：开发模式启用 SSR 以支持 HMR，生产构建也启用 SSR 以生成完整 HTML
  ssr: true,

  // Vite 开发服务器配置
  vite: {
    plugins: [tailwindcss()],
    cacheDir: process.env.VITE_CACHE_DIR || 'node_modules/.cache/vite',
    // 预构建 qrcode-generator（动态 import 在构建时需 Rollup 能解析）
    optimizeDeps: {
      include: ['qrcode-generator'],
    },
    // 开发环境代理：将 /api/ 转发到后端（模拟生产 Nginx 反代，避免跨域）
    server: {
      proxy: {
        '/api/': {
          target: process.env.NUXT_API_BASE || 'http://localhost:8080',
          changeOrigin: true,
        },
      },
    },
  },

  // 全局样式入口（含 PanziPool 设计系统）
  css: ['~/assets/css/main.css'],

  // 模块
  modules: ['@nuxt/eslint'],

  // 运行时配置：环境相关配置，避免硬编码
  runtimeConfig: {
    apiBase: process.env.NUXT_API_BASE || '',
    public: {
      // 生产构建时空字符串 = 相对路径，自动跟随当前域名
      // 本地开发时通过 .env 设置为 http://localhost:8080
      apiBase: process.env.NUXT_PUBLIC_API_BASE || '',
      // 百度统计 ID（国内用户分析）
      baiduTongjiId: '06c8d960aee8a68f0a9a229ff4a18ceb',
      // Google Analytics 4 Measurement ID（国际用户分析）
      ga4MeasurementId: process.env.NUXT_GA4_ID || 'G-TZ0LF39W77',
      adSlots: {
        homeTop: '',
        sidebar: '',
        toolBottom: '',
      },
    },
  },

  // 应用全局 head 配置：字体、基础 meta、SEO 模板
  app: {
    head: {
      htmlAttrs: {
        lang: 'zh-CN',
        class: 'light',
        'data-theme': 'light',
      },
      charset: 'utf-8',
      viewport: 'width=device-width, initial-scale=1.0',
      titleTemplate: '%s | 盘子工具站',
      title: '盘子工具站',
      meta: [
        {
          name: 'description',
          content:
            '盘子工具站 - JSON格式化、URL编码、Base64、时间戳、正则测试、JWT解析、哈希计算及图片压缩裁剪等开发者与图片工具，无需安装，隐私优先。',
        },
        { name: 'format-detection', content: 'telephone=no' },
        // 品牌主题色（移动端浏览器地址栏着色，与 logo 主色一致）
        { name: 'theme-color', content: '#6D2FE0' },
        { name: 'msapplication-TileColor', content: '#26128B' },
        { name: 'msapplication-TileImage', content: '/android-chrome-192x192.png' },
        // Open Graph（社交/IM 分享默认图）
        { property: 'og:site_name', content: '盘子工具站' },
        { property: 'og:type', content: 'website' },
        { property: 'og:locale', content: 'zh_CN' },
        { property: 'og:image', content: 'https://tool.panzipool.com/og-image.png' },
        { property: 'og:image:width', content: '1200' },
        { property: 'og:image:height', content: '630' },
        { property: 'og:image:alt', content: '盘子工具站 - 免费在线开发者工具与图片处理集合' },
        { name: 'twitter:card', content: 'summary_large_image' },
        { name: 'twitter:image', content: 'https://tool.panzipool.com/og-image.png' },
        // 百度站长平台验证
        { name: 'baidu-site-verification', content: 'codeva-KAhMB4oexB' },
        // Google Search Console 验证（部署时通过环境变量覆盖）
        ...(process.env.NUXT_GSC_VERIFICATION
          ? [{ name: 'google-site-verification', content: process.env.NUXT_GSC_VERIFICATION }]
          : []),
      ],
      link: [
        // DNS 预解析：加速外部资源连接
        { rel: 'dns-prefetch', href: 'https://fonts.googleapis.com' },
        { rel: 'dns-prefetch', href: 'https://hm.baidu.com' },
        { rel: 'dns-prefetch', href: 'https://www.googletagmanager.com' },
        // Google Fonts: Inter + Noto Sans SC + JetBrains Mono
        { rel: 'preconnect', href: 'https://fonts.googleapis.com' },
        {
          rel: 'preconnect',
          href: 'https://fonts.gstatic.com',
          crossorigin: '',
        },
        {
          rel: 'stylesheet',
          href: 'https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&family=Noto+Sans+SC:wght@400;500;700&family=JetBrains+Mono:wght@400;500&display=swap',
        },
        // Favicon 全套（v4「盘·工具」紫罗兰渐变）
        { rel: 'icon', type: 'image/x-icon', href: '/favicon.ico' },
        { rel: 'icon', type: 'image/svg+xml', href: '/favicon.svg' },
        { rel: 'icon', type: 'image/png', sizes: '16x16', href: '/favicon-16x16.png' },
        { rel: 'icon', type: 'image/png', sizes: '32x32', href: '/favicon-32x32.png' },
        { rel: 'apple-touch-icon', sizes: '180x180', href: '/apple-touch-icon.png' },
        { rel: 'manifest', href: '/site.webmanifest' },
      ],
    },
  },

  // Nitro 配置：静态预渲染（构建时生成所有路由的完整 HTML，利于 SEO / 百度收录）
  // dev 模式下 nuxt dev 会忽略此预设，使用内置开发服务器
  nitro: {
    preset: 'static',
    routeRules: {
      '/**': { prerender: true },
    },
    prerender: {
      crawlLinks: true,
      failOnError: false,
      routes: [
        '/sitemap.xml',
        '/',
        '/category/developer',
        '/category/image',
        '/category/text',
        '/category/finance',
        '/category/convert',
        '/about',
        '/privacy',
        '/tools/json-formatter',
        '/tools/regex-tester',
        '/tools/timestamp',
        '/tools/url-encode',
        '/tools/jwt-decoder',
        '/tools/base64',
        '/tools/hash',
        '/tools/cron',
        '/tools/qr-code',
        '/tools/image-compress',
        '/tools/image-crop',
        '/tools/image-convert',
        '/tools/image-watermark-remover',
        '/tools/image-watermark',
        '/tools/id-photo',
        // 文本工具
        '/tools/case-converter',
        '/tools/text-workflow',
        '/tools/text-dedupe',
        '/tools/text-replace',
        '/tools/text-reverse',
        '/tools/text-numbering',
        '/tools/text-to-html',
        '/tools/special-symbols',
        '/tools/emoji-picker',
        '/tools/fancy-text',
        '/tools/word-count',
        '/tools/text-similarity',
        '/tools/text-typesetting',
        '/tools/word-frequency',
        // 财务工具
        '/tools/rmb-uppercase',
        '/tools/check-date-uppercase',
        '/tools/english-amount-uppercase',
        '/tools/tax-calculator',
        '/tools/income-tax-calculator',
        '/tools/labor-income-tax',
        '/tools/currency-exchange',
        '/tools/world-currencies',
        '/tools/number-sum',
        '/tools/contract-payment',
        '/tools/loan-calculator',
        // 换算工具
        '/tools/length-converter',
        '/tools/area-converter',
        '/tools/volume-converter',
        '/tools/weight-converter',
        '/tools/density-converter',
        '/tools/temperature-converter',
        '/tools/pressure-converter',
        '/tools/byte-converter',
        '/tools/time-converter',
        '/tools/counting-unit-converter',
        '/tools/battery-capacity-converter',
        '/tools/geo-coordinate-converter',
        '/tools/cuboid-calculator',
      ],
    },
  },

  // 全局路由配置：无尾斜杠
  router: {
    trailingSlash: false,
  },

  // TypeScript 配置
  typescript: {
    strict: true,
    typeCheck: false,
  },

  // ESLint 配置
  eslint: {
    config: {
      stylistic: false,
    },
  },

  // 实验性功能
  experimental: {
    typedPages: true,
  },
})
