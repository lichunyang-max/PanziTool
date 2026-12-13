<script setup lang="ts">
/**
 * ToolIcon.vue - 工具卡片图标组件
 *
 * 根据工具 slug 渲染对应的差异化 SVG 图标，与首页热门工具卡片图标保持一致。
 * 未匹配的 slug 渲染默认地球图标。
 */
defineProps<{
  slug: string
}>()

const toolIconMap: Record<string, string> = {
  'json-formatter': 'json',
  'regex-tester': 'search',
  timestamp: 'clock',
  'url-encode': 'link',
  'jwt-decoder': 'key',
  base64: 'code',
  hash: 'hash',
  'image-compress': 'image',
  'image-crop': 'crop',
  'image-convert': 'convert',
  'image-watermark-remover': 'crop',
  'image-watermark': 'stamp',
  'qr-code': 'qr',
  'id-photo': 'id',
  // 第二批开发者工具
  'hex-encode': 'binary',
  'unicode-convert': 'type',
  'base-convert': 'calculator',
  'image-base64': 'image',
  'xml-formatter': 'braces',
  'yaml-formatter': 'file',
  'csv-json-convert': 'table',
  'uuid-generator': 'fingerprint',
  'mock-data': 'database',
  'string-toolkit': 'type',
  'color-converter': 'palette',
  'html-escape': 'code',
  'js-css-beautify': 'wand',
  'timezone-calculator': 'clock',
  // 第三批文本工具
  'case-converter': 'type',
  'text-workflow': 'workflow',
  'text-dedupe': 'list',
  'text-replace': 'repeat',
  'text-reverse': 'shuffle',
  'text-numbering': 'listordered',
  'text-to-html': 'code',
  'special-symbols': 'star',
  'emoji-picker': 'smile',
  'fancy-text': 'sparkle',
  'word-count': 'calculator',
  'text-similarity': 'scale',
  'text-typesetting': 'pilcrow',
  'word-frequency': 'barchart',
  // 财务工具
  'rmb-uppercase': 'yuan',
  'check-date-uppercase': 'datecheck',
  'english-amount-uppercase': 'banknote',
  'tax-calculator': 'percent',
  'income-tax-calculator': 'briefcase',
  'labor-income-tax': 'receipt',
  'currency-exchange': 'swap',
  'world-currencies': 'globe',
  'number-sum': 'sum',
  'contract-payment': 'contract',
  'loan-calculator': 'homeloan',
  // 换算工具
  'length-converter': 'ruler',
  'area-converter': 'area',
  'volume-converter': 'box',
  'weight-converter': 'scale',
  'density-converter': 'droplet',
  'temperature-converter': 'thermo',
  'pressure-converter': 'gauge',
  'byte-converter': 'database',
  'time-converter': 'clock',
  'counting-unit-converter': 'hash',
  'battery-capacity-converter': 'battery',
  'geo-coordinate-converter': 'mappin',
  'cuboid-calculator': 'box',
}
</script>

<template>
  <svg
    v-if="toolIconMap[slug] === 'json'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M8 3H7a2 2 0 0 0-2 2v5a2 2 0 0 1-2 2 2 2 0 0 1 2 2v5a2 2 0 0 0 2 2h1"/>
    <path d="M16 21h1a2 2 0 0 0 2-2v-5a2 2 0 0 1 2-2 2 2 0 0 1-2-2V5a2 2 0 0 0-2-2h-1"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'search'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <circle cx="11" cy="11" r="8"/>
    <path d="m21 21-4.3-4.3"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'clock'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <circle cx="12" cy="12" r="10"/>
    <polyline points="12 6 12 12 16 14"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'link'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"/>
    <path d="M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'key'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <circle cx="7.5" cy="15.5" r="5.5"/>
    <path d="m21 2-9.6 9.6"/>
    <path d="m15.5 7.5 3 3L22 7l-3-3"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'code'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <polyline points="16 18 22 12 16 6"/>
    <polyline points="8 6 2 12 8 18"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'hash'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <line x1="4" x2="20" y1="9" y2="9"/>
    <line x1="4" x2="20" y1="15" y2="15"/>
    <line x1="10" x2="8" y1="3" y2="21"/>
    <line x1="16" x2="14" y1="3" y2="21"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'stamp'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M5 21h14"/>
    <path d="M7 17.5h10V15a3 3 0 0 0-1.4-2.5 3 3 0 0 1-1.3-2.5V7a2.3 2.3 0 0 0-4.6 0v3a3 3 0 0 1-1.3 2.5A3 3 0 0 0 7 15z"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'image'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <rect width="18" height="18" x="3" y="3" rx="2" ry="2"/>
    <circle cx="9" cy="9" r="2"/>
    <path d="m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'binary'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <rect width="18" height="18" x="3" y="3" rx="2"/>
    <path d="M9 8v8M15 8v8M9 12h6"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'type'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <polyline points="4 7 4 4 20 4 20 7"/>
    <line x1="9" x2="15" y1="20" y2="20"/>
    <line x1="12" x2="12" y1="4" y2="20"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'calculator'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <rect width="16" height="20" x="4" y="2" rx="2"/>
    <line x1="8" x2="16" y1="6" y2="6"/>
    <line x1="8" x2="8" y1="14" y2="14"/>
    <line x1="12" x2="12" y1="14" y2="14"/>
    <line x1="16" x2="16" y1="14" y2="14"/>
    <line x1="8" x2="8" y1="18" y2="18"/>
    <line x1="12" x2="12" y1="18" y2="18"/>
    <line x1="16" x2="13" y1="18" y2="18"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'braces'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M8 3H7a2 2 0 0 0-2 2v5a2 2 0 0 1-2 2 2 2 0 0 1 2 2v5a2 2 0 0 0 2 2h1"/>
    <path d="M16 21h1a2 2 0 0 0 2-2v-5a2 2 0 0 1 2-2 2 2 0 0 1-2-2V5a2 2 0 0 0-2-2h-1"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'file'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z"/>
    <path d="M14 2v5h5"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'table'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <rect width="18" height="18" x="3" y="3" rx="2"/>
    <path d="M3 9h18M3 15h18M9 3v18M15 3v18"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'fingerprint'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M2 12C2 6.5 6.5 2 12 2a10 10 0 0 1 8 4"/>
    <path d="M5 19.5C5.5 18 6 14 6 12a6 6 0 0 1 .34-2"/>
    <path d="M17.29 21.02c.12-.6.43-2.3.5-3.02"/>
    <path d="M12 10a2 2 0 0 0-2 2c0 1.02-.1 2.32-.5 4"/>
    <path d="M8 20a2 2 0 0 0-2-2v-2a4 4 0 0 1 .5-2"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'database'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <ellipse cx="12" cy="5" rx="9" ry="3"/>
    <path d="M3 5v14a9 3 0 0 0 18 0V5"/>
    <path d="M3 12a9 3 0 0 0 18 0"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'palette'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <circle cx="13.5" cy="6.5" r=".5" fill="currentColor"/>
    <circle cx="17.5" cy="10.5" r=".5" fill="currentColor"/>
    <circle cx="8.5" cy="7.5" r=".5" fill="currentColor"/>
    <circle cx="6.5" cy="12.5" r=".5" fill="currentColor"/>
    <path d="M12 2C6.5 2 2 6.5 2 12s4.5 10 10 10c.926 0 1.648-.746 1.648-1.688 0-.437-.18-.835-.437-1.125-.29-.289-.438-.652-.438-1.125a1.64 1.64 0 0 1 1.668-1.668h1.996c3.051 0 5.555-2.503 5.555-5.554C21.965 6.012 17.461 2 12 2z"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'wand'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M15 4V2M15 16v-2M8 9h2M20 9h2M17.8 11.8 19 13M15 9h0M17.8 6.2 19 5M3 21l9-9M12.2 6.2 11 5"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'workflow'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <line x1="6" x2="6" y1="3" y2="15"/>
    <circle cx="18" cy="6" r="3"/>
    <circle cx="6" cy="18" r="3"/>
    <path d="M18 9a9 9 0 0 1-9 9"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'list'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <line x1="8" x2="21" y1="6" y2="6"/>
    <line x1="8" x2="21" y1="12" y2="12"/>
    <line x1="8" x2="21" y1="18" y2="18"/>
    <line x1="3" x2="3.01" y1="6" y2="6"/>
    <line x1="3" x2="3.01" y1="12" y2="12"/>
    <line x1="3" x2="3.01" y1="18" y2="18"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'repeat'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="m17 2 4 4-4 4"/>
    <path d="M3 11v-1a4 4 0 0 1 4-4h14"/>
    <path d="m7 22-4-4 4-4"/>
    <path d="M21 13v1a4 4 0 0 1-4 4H3"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'shuffle'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M2 18h1.4c1.3 0 2.5-.6 3.3-1.7l6.1-8.6c.7-1.1 2-1.7 3.3-1.7H22"/>
    <path d="m18 2 4 4-4 4"/>
    <path d="M2 6h1.9c1.5 0 2.9.9 3.6 2.2"/>
    <path d="M22 18h-5.9c-1.3 0-2.6-.7-3.3-1.8l-.5-.8"/>
    <path d="m18 14 4 4-4 4"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'listordered'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <line x1="10" x2="21" y1="6" y2="6"/>
    <line x1="10" x2="21" y1="12" y2="12"/>
    <line x1="10" x2="21" y1="18" y2="18"/>
    <path d="M4 6h1v4"/>
    <path d="M4 10h2"/>
    <path d="M6 18H4c0-1 2-2 2-3s-1-1.5-2-1"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'star'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'smile'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <circle cx="12" cy="12" r="10"/>
    <path d="M8 14s1.5 2 4 2 4-2 4-2"/>
    <line x1="9" x2="9.01" y1="9" y2="9"/>
    <line x1="15" x2="15.01" y1="9" y2="9"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'sparkle'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="m12 3-1.912 5.813a2 2 0 0 1-1.275 1.275L3 12l5.813 1.912a2 2 0 0 1 1.275 1.275L12 21l1.912-5.813a2 2 0 0 1 1.275-1.275L21 12l-5.813-1.912a2 2 0 0 1-1.275-1.275L12 3Z"/>
    <path d="M5 3v4"/>
    <path d="M19 17v4"/>
    <path d="M3 5h4"/>
    <path d="M17 19h4"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'scale'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="m16 16 3-8 3 8c-.87.65-1.92 1-3 1s-2.13-.35-3-1Z"/>
    <path d="m2 16 3-8 3 8c-.87.65-1.92 1-3 1s-2.13-.35-3-1Z"/>
    <path d="M7 21h10"/>
    <path d="M12 3v18"/>
    <path d="M3 7h2c2 0 5-1 7-2 2 1 5 2 7 2h2"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'pilcrow'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M13 4v16"/>
    <path d="M17 4v16"/>
    <path d="M19 4H9a4 4 0 0 0-4 4a4 4 0 0 0 4 4h8"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'barchart'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M3 3v18h18"/>
    <path d="M18 17V9"/>
    <path d="M13 17V5"/>
    <path d="M8 17v-3"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'yuan'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M12 3v18"/>
    <path d="M5 8l7 7 7-7"/>
    <path d="M5 14h14"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'datecheck'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <rect width="18" height="18" x="3" y="4" rx="2"/>
    <path d="M16 2v4M8 2v4M3 10h18"/>
    <path d="m9 16 2 2 4-4"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'banknote'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <rect width="20" height="12" x="2" y="6" rx="2"/>
    <circle cx="12" cy="12" r="2"/>
    <path d="M6 12h.01M18 12h.01"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'percent'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <line x1="19" x2="5" y1="5" y2="19"/>
    <circle cx="6.5" cy="6.5" r="2.5"/>
    <circle cx="17.5" cy="17.5" r="2.5"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'briefcase'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <rect width="20" height="14" x="2" y="7" rx="2"/>
    <path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'receipt'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M4 2v20l2-1 2 1 2-1 2 1 2-1 2 1 2-1 2 1V2l-2 1-2-1-2 1-2-1-2 1-2-1-2 1Z"/>
    <path d="M8 7h8M8 11h8M8 15h5"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'swap'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="m16 3 4 4-4 4"/>
    <path d="M20 7H4"/>
    <path d="m8 21-4-4 4-4"/>
    <path d="M4 17h16"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'globe'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <circle cx="12" cy="12" r="10"/>
    <path d="M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20"/>
    <path d="M2 12h20"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'sum'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M3 6h18"/>
    <path d="M6 6l6 12 6-12"/>
    <path d="M3 21h18"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'contract'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/>
    <path d="M14 2v6h6"/>
    <path d="M9 13h6M9 17h6"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'homeloan'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M3 10.5 12 3l9 7.5"/>
    <path d="M5 10v10h14V10"/>
    <path d="M10 20v-6h4v6"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'bank'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M3 21h18"/>
    <path d="M3 10h18"/>
    <path d="M5 6l7-3 7 3"/>
    <path d="M4 10v11M20 10v11M8 14v3M12 14v3M16 14v3"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'ruler'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <rect x="2" y="8" width="20" height="8" rx="1"/>
    <path d="M6 8v3M10 8v4M14 8v4M18 8v3"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'area'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M5 3a2 2 0 0 0-2 2"/>
    <path d="M9 3h1M14 3h1"/>
    <path d="M19 3a2 2 0 0 1 2 2"/>
    <path d="M21 9v1M21 14v1"/>
    <path d="M21 19a2 2 0 0 1-2 2"/>
    <path d="M14 21h1M9 21h1"/>
    <path d="M5 21a2 2 0 0 1-2-2"/>
    <path d="M3 14v1M3 9v1"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'box'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M21 8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16Z"/>
    <path d="m3.3 7 8.7 5 8.7-5"/>
    <path d="M12 22V12"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'droplet'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M12 2.69l5.66 5.66a8 8 0 1 1-11.31 0z"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'thermo'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M14 14.76V3.5a2.5 2.5 0 0 0-5 0v11.26a4.5 4.5 0 1 0 5 0z"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'gauge'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="m12 14 4-4"/>
    <path d="M3.34 19a10 10 0 1 1 17.32 0"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'battery'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <rect x="2" y="7" width="16" height="10" rx="2"/>
    <line x1="22" y1="11" x2="22" y2="13"/>
    <line x1="6" y1="11" x2="6" y2="13"/>
    <line x1="10" y1="11" x2="10" y2="13"/>
    <line x1="14" y1="11" x2="14" y2="13"/>
  </svg>
  <svg
    v-else-if="toolIconMap[slug] === 'mappin'"
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <path d="M20 10c0 4.993-5.539 10.193-7.399 11.799a1 1 0 0 1-1.202 0C9.539 20.193 4 14.993 4 10a8 8 0 0 1 16 0"/>
    <circle cx="12" cy="10" r="3"/>
  </svg>
  <svg
    v-else
    width="16" height="16" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    style="color: var(--pz-color-primary)" aria-hidden="true"
  >
    <circle cx="12" cy="12" r="10"/>
    <line x1="2" x2="22" y1="12" y2="12"/>
    <path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/>
  </svg>
</template>
