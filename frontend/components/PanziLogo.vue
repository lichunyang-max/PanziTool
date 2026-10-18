<script setup lang="ts">
/**
 * PanziLogo - 盘子生态品牌标识 v4「盘·工具」
 *
 * 语义：
 *   三段弧   = 三个生态板块围合成一个盘，缺口是留给未来子站的开放接口
 *   六角螺母 = 盘心工具符号，比扳手更耐缩放（16px 下依然清晰）
 *
 * 配色：垂直渐变 #AB8AFF → #6D2FE0 → #26128B（电光紫品牌色）
 *
 * 用法：
 *   <PanziLogo :size="26" />           浅底场景（渐变版）
 *   <PanziLogo :size="26" mono />      深底场景（纯白反白版）
 */
interface Props {
  /** 边长（px），默认 24 */
  size?: number | string
  /** 反白模式：深底使用，纯白渲染 */
  mono?: boolean
}

withDefaults(defineProps<Props>(), {
  size: 24,
  mono: false,
})
</script>

<template>
  <svg
    :width="size"
    :height="size"
    viewBox="0 0 110 110"
    role="img"
    aria-label="盘子工具站"
  >
    <defs>
      <linearGradient
        v-if="!mono"
        id="pz-brand-grad"
        x1="0"
        y1="0"
        x2="0"
        y2="1"
      >
        <stop offset="0" stop-color="#AB8AFF" />
        <stop offset="0.45" stop-color="#6D2FE0" />
        <stop offset="1" stop-color="#26128B" />
      </linearGradient>
    </defs>

    <!-- 盘沿：三段弧（三个生态板块围合成盘） -->
    <g
      fill="none"
      :stroke="mono ? '#ffffff' : 'url(#pz-brand-grad)'"
      stroke-width="9"
      stroke-linecap="butt"
    >
      <path d="M63.34 7.73 A48 48 0 0 1 100.11 71.42" />
      <path d="M91.77 85.85 A48 48 0 0 1 18.23 85.85" />
      <path d="M9.89 71.42 A48 48 0 0 1 46.66 7.73" />
    </g>

    <!-- 盘心：六角螺母（工具） -->
    <path
      :fill="mono ? '#ffffff' : 'url(#pz-brand-grad)'"
      fill-rule="evenodd"
      d="M81.00,55.00 L68.00,77.52 L42.00,77.52 L29.00,55.00 L42.00,32.48 L68.00,32.48 Z M66.00,55 A11,11 0 1 0 44.00,55 A11,11 0 1 0 66.00,55 Z"
    />
  </svg>
</template>
