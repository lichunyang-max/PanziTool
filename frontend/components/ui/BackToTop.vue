<script setup lang="ts">
/**
 * BackToTop - 返回顶部悬浮按钮
 *
 * 挂在 default 布局（首页、分类页等所有桌面页共用）。
 *
 * 滚动源识别：站点根节点为 #__nuxt { min-height: 100vh }，内容会把容器撑高，
 * 因此实际滚动可能发生在 window 上，而非 .pz-main-area 内部。
 * 这里不硬编码，运行时判断：.pz-main-area 自身可滚则用它，否则回退到 window。
 * 滚动监听挂在 window 的捕获阶段，内层容器滚动事件同样能捕获到。
 */

const THRESHOLD = 200

const visible = ref(false)

/** 内部可滚动容器（仅当其自身产生滚动时才返回） */
function getInnerScroller(): HTMLElement | null {
  const el = document.querySelector<HTMLElement>('.pz-main-area')
  if (!el) return null
  return el.scrollHeight > el.clientHeight + 1 ? el : null
}

/** 当前滚动距离（px） */
function getScrollTop(): number {
  const el = getInnerScroller()
  if (el) return el.scrollTop
  return window.scrollY || document.scrollingElement?.scrollTop || 0
}

/** 页面是否已出现纵向滚动条 */
function hasScrollbar(): boolean {
  if (getInnerScroller()) return true
  const se = document.scrollingElement || document.documentElement
  return se.scrollHeight > se.clientHeight + 1
}

function update() {
  visible.value = hasScrollbar() && getScrollTop() > THRESHOLD
}

function scrollToTop() {
  const el = getInnerScroller()
  if (el) {
    el.scrollTo({ top: 0, behavior: 'smooth' })
    return
  }
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

let observer: ResizeObserver | null = null

onMounted(() => {
  window.addEventListener('scroll', update, { passive: true, capture: true })
  window.addEventListener('resize', update, { passive: true })
  // 内容高度变化（筛选、展开等）后重新判断是否可滚
  if (typeof ResizeObserver !== 'undefined') {
    observer = new ResizeObserver(update)
    observer.observe(document.body)
  }
  update()
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', update, { capture: true })
  window.removeEventListener('resize', update)
  observer?.disconnect()
  observer = null
})
</script>

<template>
  <Transition name="pz-btt">
    <button
      v-show="visible"
      type="button"
      class="pz-back-to-top"
      aria-label="回到顶部"
      title="回到顶部"
      @click="scrollToTop"
    >
      <svg
        width="18"
        height="18"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        stroke-width="2"
        stroke-linecap="round"
        stroke-linejoin="round"
        aria-hidden="true"
      >
        <path d="M12 19V5" />
        <path d="m5 12 7-7 7 7" />
      </svg>
    </button>
  </Transition>
</template>

<style scoped>
.pz-back-to-top {
  position: fixed;
  right: 1.5rem;
  bottom: 2.5rem;
  z-index: 40;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  border: 1px solid var(--pz-color-border);
  border-radius: 10px;
  background-color: var(--pz-color-surface);
  color: var(--pz-color-text-secondary);
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.08);
  cursor: pointer;
  transition:
    color 0.15s ease,
    background-color 0.15s ease,
    border-color 0.15s ease;
}

.pz-back-to-top:hover {
  color: #ffffff;
  background-color: var(--pz-color-primary);
  border-color: var(--pz-color-primary);
}

.pz-back-to-top:focus-visible {
  outline: 2px solid var(--pz-color-primary);
  outline-offset: 2px;
}

.pz-back-to-top:active {
  background-color: var(--pz-color-primary-active);
  border-color: var(--pz-color-primary-active);
}

/* 进出场：淡入 + 轻微上浮 */
.pz-btt-enter-active,
.pz-btt-leave-active {
  transition:
    opacity 0.2s ease,
    transform 0.2s ease;
}

.pz-btt-enter-from,
.pz-btt-leave-to {
  opacity: 0;
  transform: translateY(8px);
}

@media (max-width: 640px) {
  .pz-back-to-top {
    right: 1rem;
    bottom: 1.5rem;
  }
}
</style>
