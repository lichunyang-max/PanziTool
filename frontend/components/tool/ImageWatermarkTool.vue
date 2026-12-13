<script setup lang="ts">
/**
 * ImageWatermarkTool.vue - 图片加水印工具
 *
 * 功能参考原生实现（tools/image-watermark.html + js/watermark.js），
 * 全部在浏览器本地通过 Canvas 完成，不调用任何后端接口：
 *   - 文字水印：内容、字体、颜色、字号（按图片宽度百分比）、加粗、描边
 *   - 图片水印：上传 Logo，按图片宽度百分比缩放
 *   - 位置：九宫格预设 + 画布拖拽自由定位
 *   - 平铺模式（画布拖拽自动禁用）、交错排列、平铺间距
 *   - 透明度、旋转角度、边距
 *   - 按住对比原图、重置设置、导出 PNG / JPG
 *
 * 预览与导出共用同一套渲染函数，画布始终按原图像素尺寸绘制，
 * 仅通过 CSS 宽度等比缩放显示，保证预览与导出结果一致且不变形。
 *
 * 事件上报：
 *   - 开始导出 / 下载 → download
 */
import {
  Download,
  Eye,
  Image as ImageIcon,
  ImagePlus,
  Info,
  RefreshCw,
  RotateCcw,
  ShieldCheck,
  Type,
  Upload,
} from 'lucide-vue-next'
import { formatFileSize } from '~/utils/tools/image'

type WatermarkType = 'text' | 'image'
type FontFamily = 'sans-serif' | 'serif' | 'monospace'
type PositionKey =
  | 'top-left'
  | 'top-center'
  | 'top-right'
  | 'middle-left'
  | 'center'
  | 'middle-right'
  | 'bottom-left'
  | 'bottom-center'
  | 'bottom-right'
type ExportFormat = 'png' | 'jpeg'

interface MarkSize {
  w: number
  h: number
  size: number
}

interface Point {
  x: number
  y: number
}

const props = withDefaults(defineProps<{ slug?: string }>(), {
  slug: 'image-watermark',
})

const route = useRoute()
const { reportEvent } = useAnalytics()

const effectiveSlug = computed(
  () => props.slug || (route.params.slug as string) || 'image-watermark',
)

// === 常量 ===
const MAX_FILE_SIZE = 10 * 1024 * 1024
const ACCEPTED_TYPES = ['image/jpeg', 'image/png', 'image/webp']

const POSITION_LABELS: Record<PositionKey, string> = {
  'top-left': '左上角',
  'top-center': '顶部居中',
  'top-right': '右上角',
  'middle-left': '左侧居中',
  center: '正中',
  'middle-right': '右侧居中',
  'bottom-left': '左下角',
  'bottom-center': '底部居中',
  'bottom-right': '右下角',
}

const POSITION_KEYS: PositionKey[] = [
  'top-left',
  'top-center',
  'top-right',
  'middle-left',
  'center',
  'middle-right',
  'bottom-left',
  'bottom-center',
  'bottom-right',
]

const FONT_OPTIONS: { value: FontFamily; label: string }[] = [
  { value: 'sans-serif', label: '无衬线（默认）' },
  { value: 'serif', label: '衬线字体' },
  { value: 'monospace', label: '等宽字体' },
]

const COLOR_PRESETS: { value: string; label: string }[] = [
  { value: '#ffffff', label: '白色' },
  { value: '#000000', label: '黑色' },
  { value: '#6d2fe0', label: '品牌紫' },
  { value: '#facc15', label: '黄色' },
]

/** 默认参数，重置设置时复用 */
const DEFAULTS = {
  type: 'text' as WatermarkType,
  text: '盘子工具站',
  font: 'sans-serif' as FontFamily,
  color: '#ffffff',
  fontSize: 5,
  bold: true,
  strokeWidth: 1,
  strokeColor: '#000000',
  logoScale: 25,
  position: 'bottom-right' as PositionKey,
  tile: false,
  shuffle: false,
  opacity: 35,
  rotate: -25,
  margin: 4,
  tileGap: 40,
}

// === 水印参数 ===
const type = ref<WatermarkType>(DEFAULTS.type)
const text = ref(DEFAULTS.text)
const font = ref<FontFamily>(DEFAULTS.font)
const color = ref(DEFAULTS.color)
const fontSize = ref(DEFAULTS.fontSize)
const bold = ref(DEFAULTS.bold)
const strokeWidth = ref(DEFAULTS.strokeWidth)
const strokeColor = ref(DEFAULTS.strokeColor)
const logoScale = ref(DEFAULTS.logoScale)
const position = ref<PositionKey>(DEFAULTS.position)
const custom = ref<Point | null>(null)
const tile = ref(DEFAULTS.tile)
const shuffle = ref(DEFAULTS.shuffle)
const opacity = ref(DEFAULTS.opacity)
const rotate = ref(DEFAULTS.rotate)
const margin = ref(DEFAULTS.margin)
const tileGap = ref(DEFAULTS.tileGap)
const format = ref<ExportFormat>('png')
const comparing = ref(false)

// === 图片状态 ===
const sourceImage = shallowRef<HTMLImageElement | null>(null)
const imageLoaded = ref(false)
const imageWidth = ref(0)
const imageHeight = ref(0)
const fileName = ref('')
const imageSize = ref(0)
const thumbUrl = ref('')
const errorMsg = ref('')
const dragover = ref(false)

// === 水印图片状态 ===
const logoImage = shallowRef<HTMLImageElement | null>(null)
const logoUrl = ref('')
const logoName = ref('')
const logoError = ref('')
const logoDragover = ref(false)

// === 预览尺寸 ===
const previewWidth = ref(0)
const dragging = ref(false)

// === 模板引用 ===
const fileInputRef = ref<HTMLInputElement | null>(null)
const logoInputRef = ref<HTMLInputElement | null>(null)
const wrapRef = ref<HTMLDivElement | null>(null)
const canvasRef = ref<HTMLCanvasElement | null>(null)

// === 计算属性 ===
const sizeText = computed(() =>
  imageWidth.value ? `${imageWidth.value} × ${imageHeight.value}` : '—',
)

const modeText = computed(() => {
  if (!imageLoaded.value) return '—'
  if (tile.value) return '平铺模式'
  if (custom.value) return '自定义位置'
  return POSITION_LABELS[position.value]
})

const renderInfoText = computed(() => {
  if (!imageLoaded.value) return '原图尺寸 —'
  const base = `原图 ${imageWidth.value} × ${imageHeight.value}`
  if (comparing.value) return `${base} · 对比模式`
  if (type.value === 'image' && !logoImage.value) return `${base} · 请先上传水印图片`
  if (type.value === 'text' && !text.value.trim()) return `${base} · 请输入水印文字`
  return `${base} · ${modeText.value} · 透明度 ${opacity.value}%`
})

const canvasStatus = computed(() => {
  if (!imageLoaded.value) return '请先上传图片'
  if (comparing.value) return '正在对比原图'
  if (type.value === 'text' && !text.value.trim()) return '请输入水印文字'
  if (type.value === 'image' && !logoImage.value) return '请先上传水印图片'
  return tile.value ? '平铺模式预览' : '水印预览'
})

const dragTipText = computed(() => (tile.value ? '平铺模式 · 拖拽已禁用' : '拖拽水印可调整位置'))

const canvasStyle = computed(() =>
  previewWidth.value > 0 ? { width: `${previewWidth.value}px` } : {},
)

// === 工具函数 ===
function clamp(v: number, min: number, max: number): number {
  return Math.min(max, Math.max(min, v))
}

function sanitizeName(name: string): string {
  return name.replace(/[\\/:*?"<>|]/g, '-').trim()
}

/** 按容器可用宽度计算预览画布的 CSS 宽度（不放大超过原图） */
function updatePreviewWidth() {
  const wrap = wrapRef.value
  if (!wrap || !imageWidth.value) return
  const avail = wrap.clientWidth - 32
  if (avail <= 0) return
  previewWidth.value = Math.max(1, Math.round(Math.min(avail, imageWidth.value)))
}

// === 渲染（预览与导出共用） ===
function applyFont(ctx: CanvasRenderingContext2D, size: number) {
  ctx.font = `${bold.value ? '700' : '400'} ${size}px ${font.value}`
}

function getMarkSize(ctx: CanvasRenderingContext2D, imgW: number): MarkSize {
  if (type.value === 'text') {
    const size = Math.max(6, (imgW * fontSize.value) / 100)
    applyFont(ctx, size)
    const textW = ctx.measureText(text.value || ' ').width
    return { w: textW, h: size * 1.15, size }
  }
  const logo = logoImage.value
  if (!logo) return { w: 0, h: 0, size: 0 }
  const lw = (imgW * logoScale.value) / 100
  const ratio = logo.naturalHeight / (logo.naturalWidth || 1)
  return { w: lw, h: lw * ratio, size: lw }
}

function getCenter(bw: number, bh: number, imgW: number, imgH: number): Point {
  const c = custom.value
  if (c) return { x: c.x * imgW, y: c.y * imgH }

  const pad = (imgW * margin.value) / 100
  const p = position.value
  let x = imgW / 2
  let y = imgH / 2
  if (p.endsWith('left')) x = pad + bw / 2
  else if (p.endsWith('right')) x = imgW - pad - bw / 2
  if (p.startsWith('top')) y = pad + bh / 2
  else if (p.startsWith('bottom')) y = imgH - pad - bh / 2
  return { x, y }
}

function drawMark(
  ctx: CanvasRenderingContext2D,
  cx: number,
  cy: number,
  mark: MarkSize,
  rad: number,
) {
  ctx.save()
  ctx.translate(cx, cy)
  ctx.rotate(rad)

  if (type.value === 'text') {
    ctx.textAlign = 'center'
    ctx.textBaseline = 'middle'
    applyFont(ctx, mark.size)
    if (strokeWidth.value > 0) {
      ctx.lineJoin = 'round'
      ctx.lineWidth = strokeWidth.value * Math.max(1, mark.size / 42)
      ctx.strokeStyle = strokeColor.value
      ctx.strokeText(text.value, 0, 0)
    }
    ctx.fillStyle = color.value
    ctx.fillText(text.value, 0, 0)
  } else {
    const logo = logoImage.value
    if (logo) {
      ctx.drawImage(logo, -mark.w / 2, -mark.h / 2, mark.w, mark.h)
    }
  }

  ctx.restore()
}

/** 按真实图片像素绘制：先铺原图，再叠加水印 */
function render() {
  const canvas = canvasRef.value
  const img = sourceImage.value
  if (!canvas || !img) return

  const imgW = img.naturalWidth || imageWidth.value
  const imgH = img.naturalHeight || imageHeight.value
  if (!imgW || !imgH) return

  if (canvas.width !== imgW) canvas.width = imgW
  if (canvas.height !== imgH) canvas.height = imgH

  const ctx = canvas.getContext('2d')
  if (!ctx) return

  ctx.clearRect(0, 0, imgW, imgH)
  ctx.drawImage(img, 0, 0, imgW, imgH)

  // 对比模式、水印内容缺失时只显示原图
  if (comparing.value) return
  if (type.value === 'text' && !text.value.trim()) return
  if (type.value === 'image' && !logoImage.value) return

  const mark = getMarkSize(ctx, imgW)
  if (!mark.w || !mark.h) return

  const rad = (rotate.value * Math.PI) / 180
  const absC = Math.abs(Math.cos(rad))
  const absS = Math.abs(Math.sin(rad))
  // 旋转后水印的外接尺寸，用于平铺时的边界延伸与边距对齐
  const bw = mark.w * absC + mark.h * absS
  const bh = mark.w * absS + mark.h * absC

  ctx.save()
  ctx.globalAlpha = clamp(opacity.value / 100, 0, 1)

  if (tile.value) {
    // 平铺间距按图片宽度千分比换算，保证大图小图观感一致
    const gap = (imgW * tileGap.value) / 1000
    const stepX = Math.max(mark.w + gap, mark.w * 0.6)
    const stepY = Math.max(mark.h + gap, mark.h * 0.6)
    let row = 0
    for (let y = -bh; y < imgH + bh; y += stepY) {
      const offsetX = shuffle.value && row % 2 ? stepX / 2 : 0
      for (let x = -bw + offsetX; x < imgW + bw; x += stepX) {
        drawMark(ctx, x, y, mark, rad)
      }
      row++
    }
  } else {
    const center = getCenter(bw, bh, imgW, imgH)
    drawMark(ctx, center.x, center.y, mark, rad)
  }

  ctx.restore()
}

// 参数变化后实时重绘（flush: 'post' 保证 canvas 已挂载）
watch(
  [
    type,
    text,
    font,
    color,
    fontSize,
    bold,
    strokeWidth,
    strokeColor,
    logoImage,
    logoScale,
    position,
    custom,
    tile,
    shuffle,
    opacity,
    rotate,
    margin,
    tileGap,
    comparing,
    imageLoaded,
  ],
  () => render(),
  { flush: 'post' },
)

// === 原图上传 ===
function triggerFileInput() {
  fileInputRef.value?.click()
}

function onDragOver(e: DragEvent) {
  e.preventDefault()
  dragover.value = true
}

function onDragLeave() {
  dragover.value = false
}

function onDrop(e: DragEvent) {
  e.preventDefault()
  dragover.value = false
  const file = e.dataTransfer?.files?.[0]
  if (file) handleFile(file)
}

function onFileChange(e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  if (file) handleFile(file)
  input.value = ''
}

function applyImage(img: HTMLImageElement, name: string, size: number, thumb: string) {
  sourceImage.value = img
  imageWidth.value = img.naturalWidth
  imageHeight.value = img.naturalHeight
  fileName.value = name
  imageSize.value = size
  thumbUrl.value = thumb
  custom.value = null
  comparing.value = false
  errorMsg.value = ''
  imageLoaded.value = true
  nextTick(() => {
    updatePreviewWidth()
    render()
  })
}

function handleFile(file: File) {
  if (!ACCEPTED_TYPES.includes(file.type)) {
    errorMsg.value = '仅支持 JPG / PNG / WEBP 格式的图片。'
    return
  }
  if (file.size > MAX_FILE_SIZE) {
    errorMsg.value = `图片大小不能超过 ${MAX_FILE_SIZE / 1024 / 1024}MB。`
    return
  }
  errorMsg.value = ''

  const reader = new FileReader()
  reader.onload = () => {
    const dataUrl = reader.result as string
    const img = new Image()
    img.onload = () => {
      applyImage(img, file.name, file.size, dataUrl)
    }
    img.onerror = () => {
      errorMsg.value = '图片加载失败，请重试。'
    }
    img.src = dataUrl
  }
  reader.readAsDataURL(file)
}

/** 生成 1200 × 800 渐变示例图，供用户直接体验 */
function loadSample() {
  const w = 1200
  const h = 800
  const canvas = document.createElement('canvas')
  canvas.width = w
  canvas.height = h
  const ctx = canvas.getContext('2d')
  if (!ctx) return

  const grad = ctx.createLinearGradient(0, 0, w, h)
  grad.addColorStop(0, '#6d2fe0')
  grad.addColorStop(0.5, '#ab8aff')
  grad.addColorStop(1, '#26128b')
  ctx.fillStyle = grad
  ctx.fillRect(0, 0, w, h)

  ctx.fillStyle = 'rgba(255,255,255,0.10)'
  ctx.beginPath()
  ctx.arc(980, 160, 170, 0, Math.PI * 2)
  ctx.fill()
  ctx.beginPath()
  ctx.arc(160, 690, 220, 0, Math.PI * 2)
  ctx.fill()

  ctx.textAlign = 'center'
  ctx.textBaseline = 'middle'
  ctx.fillStyle = '#ffffff'
  ctx.font = '700 68px sans-serif'
  ctx.fillText('盘子工具站', w / 2, h / 2 - 30)
  ctx.font = '400 26px sans-serif'
  ctx.fillStyle = 'rgba(255,255,255,0.85)'
  ctx.fillText('DEMO IMAGE · 1200 × 800 · 本地处理示例', w / 2, h / 2 + 40)

  const dataUrl = canvas.toDataURL('image/png')
  const img = new Image()
  img.onload = () => applyImage(img, '示例图.png', 0, dataUrl)
  img.src = dataUrl
}

function removeImage() {
  imageLoaded.value = false
  imageWidth.value = 0
  imageHeight.value = 0
  fileName.value = ''
  imageSize.value = 0
  thumbUrl.value = ''
  sourceImage.value = null
  previewWidth.value = 0
  custom.value = null
  comparing.value = false
  errorMsg.value = ''
}

// === 水印图片上传 ===
function triggerLogoInput() {
  logoInputRef.value?.click()
}

function onLogoChange(e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  if (file) handleLogoFile(file)
  input.value = ''
}

function onLogoDragOver(e: DragEvent) {
  e.preventDefault()
  logoDragover.value = true
}

function onLogoDrop(e: DragEvent) {
  e.preventDefault()
  logoDragover.value = false
  const file = e.dataTransfer?.files?.[0]
  if (file) handleLogoFile(file)
}

function handleLogoFile(file: File) {
  if (!ACCEPTED_TYPES.includes(file.type)) {
    logoError.value = '水印图片仅支持 PNG / JPG / WEBP 格式。'
    return
  }
  if (file.size > MAX_FILE_SIZE) {
    logoError.value = `水印图片不能超过 ${MAX_FILE_SIZE / 1024 / 1024}MB。`
    return
  }
  logoError.value = ''

  const reader = new FileReader()
  reader.onload = () => {
    const dataUrl = reader.result as string
    const img = new Image()
    img.onload = () => {
      logoImage.value = img
      logoUrl.value = dataUrl
      logoName.value = file.name
      render()
    }
    img.onerror = () => {
      logoError.value = '水印图片加载失败，请重试。'
    }
    img.src = dataUrl
  }
  reader.readAsDataURL(file)
}

function clearLogo() {
  logoImage.value = null
  logoUrl.value = ''
  logoName.value = ''
  logoError.value = ''
}

// === 位置与拖拽 ===
function setPosition(key: PositionKey) {
  position.value = key
  custom.value = null
  // 选中九宫格自动退出平铺模式
  tile.value = false
}

function toNormalized(e: PointerEvent): Point | null {
  const canvas = canvasRef.value
  if (!canvas) return null
  const rect = canvas.getBoundingClientRect()
  if (!rect.width || !rect.height) return null
  return {
    x: clamp((e.clientX - rect.left) / rect.width, 0, 1),
    y: clamp((e.clientY - rect.top) / rect.height, 0, 1),
  }
}

function onCanvasPointerDown(e: PointerEvent) {
  if (!imageLoaded.value || comparing.value || tile.value) return
  const p = toNormalized(e)
  if (!p) return
  e.preventDefault()
  dragging.value = true
  custom.value = p
  canvasRef.value?.setPointerCapture(e.pointerId)
}

function onCanvasPointerMove(e: PointerEvent) {
  if (!dragging.value) return
  const p = toNormalized(e)
  if (p) custom.value = p
}

function onCanvasPointerUp(e: PointerEvent) {
  if (!dragging.value) return
  dragging.value = false
  const canvas = canvasRef.value
  if (canvas?.hasPointerCapture(e.pointerId)) {
    canvas.releasePointerCapture(e.pointerId)
  }
}

// === 对比原图 / 重置 ===
function startCompare() {
  if (!imageLoaded.value) return
  comparing.value = true
}

function endCompare() {
  comparing.value = false
}

function resetSettings() {
  type.value = DEFAULTS.type
  text.value = DEFAULTS.text
  font.value = DEFAULTS.font
  color.value = DEFAULTS.color
  fontSize.value = DEFAULTS.fontSize
  bold.value = DEFAULTS.bold
  strokeWidth.value = DEFAULTS.strokeWidth
  strokeColor.value = DEFAULTS.strokeColor
  logoScale.value = DEFAULTS.logoScale
  position.value = DEFAULTS.position
  custom.value = null
  tile.value = DEFAULTS.tile
  shuffle.value = DEFAULTS.shuffle
  opacity.value = DEFAULTS.opacity
  rotate.value = DEFAULTS.rotate
  margin.value = DEFAULTS.margin
  tileGap.value = DEFAULTS.tileGap
  comparing.value = false
}

// === 导出 ===
function downloadImage() {
  if (!imageLoaded.value) {
    errorMsg.value = '请先上传图片。'
    return
  }
  const canvas = canvasRef.value
  if (!canvas) return

  // 导出前重绘一次，确保画布内容与当前参数一致
  render()
  reportEvent('download', effectiveSlug.value)

  const isJpeg = format.value === 'jpeg'
  const mime = isJpeg ? 'image/jpeg' : 'image/png'
  const dataUrl = isJpeg ? canvas.toDataURL(mime, 0.92) : canvas.toDataURL(mime)

  const base = sanitizeName(fileName.value.replace(/\.[^.]+$/, '')) || 'image'
  const link = document.createElement('a')
  link.href = dataUrl
  link.download = `${base}-水印.${isJpeg ? 'jpg' : 'png'}`
  document.body.appendChild(link)
  link.click()
  link.remove()
}

// === 窗口尺寸变化 ===
let resizeTimer: ReturnType<typeof setTimeout> | null = null
function onWindowResize() {
  if (!imageLoaded.value) return
  if (resizeTimer) clearTimeout(resizeTimer)
  resizeTimer = setTimeout(() => updatePreviewWidth(), 150)
}

onMounted(() => {
  if (import.meta.client) window.addEventListener('resize', onWindowResize)
})

onUnmounted(() => {
  if (import.meta.client) {
    window.removeEventListener('resize', onWindowResize)
    if (resizeTimer) clearTimeout(resizeTimer)
  }
})
</script>

<template>
  <div>
    <!-- 1. 隐私提示 -->
    <div class="iwm-privacy pz-card">
      <ShieldCheck class="iwm-privacy__icon" aria-hidden="true" />
      <p>
        所有图片与水印内容均在浏览器本地通过 Canvas 处理，不会上传到服务器，关闭页面后数据即被清除。
      </p>
    </div>

    <!-- 2. 上传区 -->
    <section class="pz-card iwm-upload" aria-labelledby="iwm-upload-title">
      <div class="iwm-upload__head">
        <h2 id="iwm-upload-title" class="iwm-upload__title">
          <ImageIcon
            class="w-[18px] h-[18px]"
            style="color: var(--pz-color-primary)"
            aria-hidden="true"
          />
          上传图片
        </h2>
        <button type="button" class="pz-btn-secondary" @click="loadSample">使用示例图</button>
      </div>

      <input
        ref="fileInputRef"
        type="file"
        class="hidden"
        accept="image/jpeg,image/png,image/webp"
        aria-hidden="true"
        @change="onFileChange"
      >

      <div
        v-if="!imageLoaded"
        class="iwm-dropzone"
        :class="{ 'is-active': dragover }"
        role="button"
        tabindex="0"
        aria-label="选择或拖拽图片"
        @click="triggerFileInput"
        @keydown.enter.prevent="triggerFileInput"
        @keydown.space.prevent="triggerFileInput"
        @dragover="onDragOver"
        @dragenter="onDragOver"
        @dragleave="onDragLeave"
        @drop="onDrop"
      >
        <div class="iwm-dropzone__icon">
          <Upload class="w-[26px] h-[26px]" aria-hidden="true" />
        </div>
        <p class="iwm-dropzone__title">拖拽图片到此处或点击上传</p>
        <p class="iwm-dropzone__hint">支持 JPG / PNG / WEBP，单文件最大 10MB</p>
      </div>

      <div v-else class="iwm-file">
        <img :src="thumbUrl" alt="已上传图片缩略图" >
        <div class="iwm-file__text">
          <p class="iwm-file__name">{{ fileName }}</p>
          <p class="iwm-file__sub">
            {{ imageWidth }} × {{ imageHeight }} px
            <template v-if="imageSize"> · {{ formatFileSize(imageSize) }} </template>
          </p>
        </div>
        <span class="iwm-badge">本地处理</span>
        <button type="button" class="pz-btn-secondary" @click="removeImage">移除</button>
      </div>

      <p v-if="errorMsg" class="iwm-error" role="alert">{{ errorMsg }}</p>
    </section>

    <!-- 3. 加水印工作区 -->
    <section class="pz-card iwm-editor" aria-labelledby="iwm-editor-title">
      <div class="iwm-editor__head">
        <div>
          <h2 id="iwm-editor-title" class="iwm-editor__title">加水印工作区</h2>
          <p class="iwm-editor__sub">文字水印与图片水印均按原图像素同步渲染，所见即所得</p>
        </div>
        <div class="iwm-editor__tools">
          <button
            type="button"
            class="pz-btn-secondary"
            :disabled="!imageLoaded"
            @click="triggerFileInput"
          >
            <RefreshCw class="w-4 h-4" aria-hidden="true" />
            更换图片
          </button>
          <button
            type="button"
            class="pz-btn-secondary"
            :class="{ 'is-active': comparing }"
            :disabled="!imageLoaded"
            @pointerdown.prevent="startCompare"
            @pointerup="endCompare"
            @pointerleave="endCompare"
            @pointercancel="endCompare"
          >
            <Eye class="w-4 h-4" aria-hidden="true" />
            对比原图
          </button>
        </div>
      </div>

      <div class="iwm-editor__body">
        <!-- 左：预览 -->
        <div class="iwm-editor__main">
          <div class="iwm-canvas">
            <div class="iwm-canvas__topbar">
              <span>{{ canvasStatus }}</span>
              <span class="iwm-canvas__mode">{{ modeText }}</span>
            </div>

            <div ref="wrapRef" class="iwm-canvas__wrap">
              <canvas
                v-if="imageLoaded"
                ref="canvasRef"
                class="iwm-canvas__el"
                :class="{
                  'is-dragging': dragging,
                  'is-locked': tile || comparing,
                }"
                :style="canvasStyle"
                aria-label="加水印预览画布"
                @pointerdown="onCanvasPointerDown"
                @pointermove="onCanvasPointerMove"
                @pointerup="onCanvasPointerUp"
                @pointercancel="onCanvasPointerUp"
              />
              <div v-else class="iwm-empty">请先上传图片或使用示例图</div>
              <span v-if="imageLoaded" class="iwm-drag-tip">
                {{ dragTipText }}
              </span>
            </div>
          </div>

          <div class="iwm-foot">
            <div class="iwm-foot__info">
              <p class="iwm-foot__size">{{ renderInfoText }}</p>
              <div class="iwm-foot__format">
                <label class="iwm-foot__label" for="iwm-format">导出格式</label>
                <select
                  id="iwm-format"
                  v-model="format"
                  class="pz-input iwm-select iwm-select--sm"
                  aria-label="导出格式"
                >
                  <option value="png">PNG 无损</option>
                  <option value="jpeg">JPG 高质量</option>
                </select>
              </div>
            </div>
            <div class="iwm-foot__actions">
              <button
                type="button"
                class="pz-btn-secondary"
                :disabled="!imageLoaded"
                @click="resetSettings"
              >
                <RotateCcw class="w-4 h-4" aria-hidden="true" />
                重置设置
              </button>
              <button
                type="button"
                class="pz-btn-primary"
                :disabled="!imageLoaded"
                @click="downloadImage"
              >
                <Download class="w-4 h-4" aria-hidden="true" />
                下载图片
              </button>
            </div>
          </div>
        </div>

        <!-- 右：设置面板 -->
        <aside class="iwm-settings" aria-label="水印设置">
          <fieldset class="iwm-fieldset" :disabled="!imageLoaded">
            <div class="iwm-tabs" role="tablist" aria-label="水印类型">
              <button
                type="button"
                class="iwm-tab"
                role="tab"
                :data-active="type === 'text'"
                :aria-selected="type === 'text'"
                @click="type = 'text'"
              >
                <Type class="w-3.5 h-3.5" aria-hidden="true" />
                文字水印
              </button>
              <button
                type="button"
                class="iwm-tab"
                role="tab"
                :data-active="type === 'image'"
                :aria-selected="type === 'image'"
                @click="type = 'image'"
              >
                <ImagePlus class="w-3.5 h-3.5" aria-hidden="true" />
                图片水印
              </button>
            </div>

            <!-- 文字水印 -->
            <div v-show="type === 'text'" class="iwm-group" role="tabpanel">
              <div class="iwm-field">
                <label class="pz-label" for="iwm-text">水印文字</label>
                <input
                  id="iwm-text"
                  v-model="text"
                  class="pz-input iwm-text-input"
                  type="text"
                  maxlength="60"
                  placeholder="输入水印文字"
                >
              </div>

              <div class="iwm-row">
                <div class="iwm-field">
                  <label class="pz-label" for="iwm-font">字体</label>
                  <select id="iwm-font" v-model="font" class="pz-input iwm-select">
                    <option v-for="item in FONT_OPTIONS" :key="item.value" :value="item.value">
                      {{ item.label }}
                    </option>
                  </select>
                </div>
                <div class="iwm-field">
                  <label class="pz-label" for="iwm-color">文字颜色</label>
                  <div class="iwm-color">
                    <input
                      id="iwm-color"
                      v-model="color"
                      type="color"
                      class="iwm-color__input"
                      aria-label="文字颜色"
                    >
                    <div class="iwm-swatches" role="group" aria-label="颜色预设">
                      <button
                        v-for="preset in COLOR_PRESETS"
                        :key="preset.value"
                        type="button"
                        class="iwm-swatch"
                        :class="{
                          'is-active': color.toLowerCase() === preset.value,
                        }"
                        :style="{ '--iwm-swatch': preset.value }"
                        :title="preset.label"
                        :aria-label="preset.label"
                        @click="color = preset.value"
                      />
                    </div>
                  </div>
                </div>
              </div>

              <div class="iwm-row">
                <div class="iwm-field">
                  <label class="pz-label" for="iwm-font-size">
                    文字大小
                    <span class="iwm-value">{{ fontSize }}%</span>
                  </label>
                  <input
                    id="iwm-font-size"
                    v-model.number="fontSize"
                    type="range"
                    min="1"
                    max="14"
                    step="0.5"
                    class="iwm-range"
                  >
                  <p class="pz-hint">按图片宽度的百分比计算</p>
                </div>
                <div class="iwm-field">
                  <label class="pz-label" for="iwm-stroke-width">
                    描边宽度
                    <span class="iwm-value">{{ strokeWidth }}px</span>
                  </label>
                  <input
                    id="iwm-stroke-width"
                    v-model.number="strokeWidth"
                    type="range"
                    min="0"
                    max="6"
                    step="0.5"
                    class="iwm-range"
                  >
                  <p class="pz-hint">深色图片建议开启描边</p>
                </div>
              </div>

              <div class="iwm-row iwm-row--compact">
                <button
                  type="button"
                  class="iwm-toggle"
                  role="switch"
                  :aria-checked="bold"
                  @click="bold = !bold"
                >
                  <span class="iwm-toggle__track">
                    <span class="iwm-toggle__knob" />
                  </span>
                  <span>加粗文字</span>
                </button>
                <div class="iwm-inline-color">
                  <label for="iwm-stroke-color">描边颜色</label>
                  <input
                    id="iwm-stroke-color"
                    v-model="strokeColor"
                    type="color"
                    class="iwm-color__input iwm-color__input--sm"
                    aria-label="描边颜色"
                  >
                </div>
              </div>
            </div>

            <!-- 图片水印 -->
            <div v-show="type === 'image'" class="iwm-group" role="tabpanel">
              <div class="iwm-field">
                <span class="pz-label">水印图片</span>
                <input
                  ref="logoInputRef"
                  type="file"
                  class="hidden"
                  accept="image/png,image/jpeg,image/webp"
                  aria-hidden="true"
                  @change="onLogoChange"
                >
                <div
                  class="iwm-logo"
                  :class="{ 'is-active': logoDragover }"
                  role="button"
                  tabindex="0"
                  aria-label="上传水印图片"
                  @click="triggerLogoInput"
                  @keydown.enter.prevent="triggerLogoInput"
                  @keydown.space.prevent="triggerLogoInput"
                  @dragover="onLogoDragOver"
                  @dragenter="onLogoDragOver"
                  @dragleave="logoDragover = false"
                  @drop="onLogoDrop"
                >
                  <img v-if="logoUrl" :src="logoUrl" alt="水印图片预览" >
                  <div v-else class="iwm-logo__placeholder">
                    <ImagePlus class="w-5 h-5" aria-hidden="true" />
                    <span>点击上传水印图片（Logo）</span>
                  </div>
                </div>
                <div class="iwm-logo__foot">
                  <span class="pz-hint">
                    {{ logoUrl ? logoName : '推荐 PNG 透明背景图片' }}
                  </span>
                  <button v-if="logoUrl" type="button" class="iwm-link" @click="clearLogo">
                    移除
                  </button>
                </div>
              </div>

              <div class="iwm-field">
                <label class="pz-label" for="iwm-logo-scale">
                  图片大小
                  <span class="iwm-value">{{ logoScale }}%</span>
                </label>
                <input
                  id="iwm-logo-scale"
                  v-model.number="logoScale"
                  type="range"
                  min="5"
                  max="80"
                  step="1"
                  class="iwm-range"
                >
                <p class="pz-hint">按图片宽度的百分比计算</p>
              </div>

              <p v-if="logoError" class="iwm-error">{{ logoError }}</p>
              <p v-else-if="!logoUrl" class="iwm-warn">尚未上传水印图片，预览只显示原图。</p>
            </div>

            <!-- 通用设置 -->
            <div class="iwm-group">
              <h3 class="iwm-group__title">水印位置</h3>
              <div class="iwm-pos-grid" role="group" aria-label="水印位置">
                <button
                  v-for="key in POSITION_KEYS"
                  :key="key"
                  type="button"
                  class="iwm-pos"
                  :data-pos="key"
                  :data-active="!custom && position === key"
                  :title="POSITION_LABELS[key]"
                  :aria-label="POSITION_LABELS[key]"
                  @click="setPosition(key)"
                >
                  <span class="iwm-pos__dot" />
                </button>
              </div>
              <p class="pz-hint">也可直接拖拽预览画布中的水印自由定位，拖拽后取消九宫格选中。</p>

              <div class="iwm-row iwm-row--switch">
                <button
                  type="button"
                  class="iwm-toggle"
                  role="switch"
                  :aria-checked="tile"
                  @click="tile = !tile"
                >
                  <span class="iwm-toggle__track">
                    <span class="iwm-toggle__knob" />
                  </span>
                  <span>平铺水印</span>
                </button>
                <button
                  type="button"
                  class="iwm-toggle"
                  role="switch"
                  :aria-checked="shuffle"
                  :disabled="!tile"
                  @click="shuffle = !shuffle"
                >
                  <span class="iwm-toggle__track">
                    <span class="iwm-toggle__knob" />
                  </span>
                  <span>交错排列</span>
                </button>
              </div>

              <div class="iwm-field">
                <label class="pz-label" for="iwm-opacity">
                  透明度
                  <span class="iwm-value">{{ opacity }}%</span>
                </label>
                <input
                  id="iwm-opacity"
                  v-model.number="opacity"
                  type="range"
                  min="0"
                  max="100"
                  step="1"
                  class="iwm-range"
                >
              </div>

              <div class="iwm-field">
                <label class="pz-label" for="iwm-rotate">
                  旋转角度
                  <span class="iwm-value">{{ rotate }}°</span>
                </label>
                <input
                  id="iwm-rotate"
                  v-model.number="rotate"
                  type="range"
                  min="-180"
                  max="180"
                  step="1"
                  class="iwm-range"
                >
              </div>

              <div class="iwm-row">
                <div class="iwm-field">
                  <label class="pz-label" for="iwm-margin">
                    边距
                    <span class="iwm-value">{{ margin }}%</span>
                  </label>
                  <input
                    id="iwm-margin"
                    v-model.number="margin"
                    type="range"
                    min="0"
                    max="15"
                    step="1"
                    class="iwm-range"
                  >
                </div>
                <div class="iwm-field">
                  <label class="pz-label" for="iwm-tile-gap">
                    平铺间距
                    <span class="iwm-value">{{ tileGap }}px</span>
                  </label>
                  <input
                    id="iwm-tile-gap"
                    v-model.number="tileGap"
                    type="range"
                    min="10"
                    max="200"
                    step="5"
                    class="iwm-range"
                    :disabled="!tile"
                  >
                </div>
              </div>

              <div class="iwm-hint-box">
                <Info class="w-[14px] h-[14px]" aria-hidden="true" />
                <span> 提示：按住「对比原图」按钮可查看处理前效果；开启平铺后拖拽将被禁用。 </span>
              </div>
            </div>

            <div class="iwm-summary">
              <div>
                <span>原图尺寸</span>
                <strong>{{ sizeText }}</strong>
              </div>
              <div>
                <span>水印模式</span>
                <strong>{{ modeText }}</strong>
              </div>
              <div>
                <span>导出格式</span>
                <strong>{{ format === 'png' ? 'PNG 无损' : 'JPG 高质量' }}</strong>
              </div>
            </div>
          </fieldset>
        </aside>
      </div>
    </section>
  </div>
</template>

<style scoped>
/* === 隐私提示 === */
.iwm-privacy {
  display: flex;
  align-items: flex-start;
  gap: 0.625rem;
  padding: 0.875rem 1rem;
  margin-bottom: 1rem;
  color: var(--pz-state-info);
  background-color: var(--pz-state-info-bg);
  border-color: var(--pz-state-info-border);
}
.iwm-privacy__icon {
  flex-shrink: 0;
  width: 18px;
  height: 18px;
  margin-top: 0.1rem;
}
.iwm-privacy p {
  margin: 0;
  color: var(--pz-color-text-primary);
  font-size: var(--pz-text-sm);
  line-height: 1.55;
}

/* === 上传区 === */
.iwm-upload {
  padding: 1rem;
  margin-bottom: 1rem;
}
.iwm-upload__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  flex-wrap: wrap;
  margin-bottom: 0.75rem;
}
.iwm-upload__title {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  margin: 0;
  font-size: var(--pz-text-base);
  font-weight: var(--pz-weight-semibold);
  color: var(--pz-color-text-primary);
}
.iwm-dropzone {
  padding: 2rem 1.5rem;
  text-align: center;
  cursor: pointer;
  border: 2px dashed var(--pz-color-border-strong);
  border-radius: var(--pz-radius-lg);
  background-color: var(--pz-color-bg-secondary);
  transition:
    border-color 0.15s ease,
    background-color 0.15s ease;
}
.iwm-dropzone:hover,
.iwm-dropzone.is-active {
  border-color: var(--pz-color-primary);
  background-color: var(--pz-color-primary-lightest);
}
.iwm-dropzone__icon {
  width: 52px;
  height: 52px;
  margin: 0 auto 0.625rem;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 14px;
  color: var(--pz-color-primary);
  background: var(--pz-color-primary-light);
}
.iwm-dropzone__title {
  margin: 0;
  font-size: var(--pz-text-sm);
  font-weight: var(--pz-weight-medium);
  color: var(--pz-color-text-primary);
}
.iwm-dropzone__hint {
  margin: 0.25rem 0 0;
  font-size: var(--pz-text-xs);
  color: var(--pz-color-text-tertiary);
}
.iwm-file {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  padding: 0.75rem;
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-md);
  background: var(--pz-color-bg-secondary);
}
.iwm-file img {
  width: 52px;
  height: 52px;
  object-fit: cover;
  border-radius: var(--pz-radius-md);
  border: 1px solid var(--pz-color-border);
  background: #fff;
}
.iwm-file__text {
  min-width: 0;
  flex: 1;
}
.iwm-file__name {
  margin: 0;
  font-size: var(--pz-text-sm);
  font-weight: var(--pz-weight-medium);
  color: var(--pz-color-text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.iwm-file__sub {
  margin: 0.15rem 0 0;
  font-size: var(--pz-text-xs);
  color: var(--pz-color-text-tertiary);
}
.iwm-badge {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  padding: 0.2rem 0.55rem;
  border: 1px solid var(--pz-state-success-border);
  border-radius: var(--pz-radius-full);
  background: var(--pz-state-success-bg);
  color: var(--pz-state-success);
  font-size: 11px;
  font-weight: 600;
}
.iwm-error {
  margin: 0.75rem 0 0;
  font-size: var(--pz-text-sm);
  color: var(--pz-state-error);
}

/* === 编辑器 === */
.iwm-editor {
  padding: 0;
  overflow: hidden;
  margin-bottom: 1rem;
}
.iwm-editor__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding: 0.875rem 1rem;
  border-bottom: 1px solid var(--pz-color-border);
  background: var(--pz-color-surface);
}
.iwm-editor__title {
  margin: 0;
  font-size: var(--pz-text-base);
  font-weight: var(--pz-weight-semibold);
  color: var(--pz-color-text-primary);
}
.iwm-editor__sub {
  margin: 0.15rem 0 0;
  font-size: var(--pz-text-xs);
  color: var(--pz-color-text-tertiary);
}
.iwm-editor__tools {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
}
.iwm-editor__tools button.is-active {
  color: var(--pz-color-primary);
  border-color: var(--pz-color-primary-border);
  background: var(--pz-color-primary-lightest);
}
.iwm-editor__body {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
}
@media (min-width: 1024px) {
  .iwm-editor__body {
    grid-template-columns: minmax(0, 1fr) 300px;
  }
}
.iwm-editor__main {
  min-width: 0;
  padding: 1rem;
  background: var(--pz-color-bg-secondary);
}

/* === 画布 === */
.iwm-canvas {
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-lg);
  overflow: hidden;
  background: var(--pz-color-surface);
}
.iwm-canvas__topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 0.5rem 0.75rem;
  border-bottom: 1px solid var(--pz-color-border);
  color: var(--pz-color-text-secondary);
  font-size: var(--pz-text-xs);
}
.iwm-canvas__mode {
  color: var(--pz-color-primary);
  font-family: var(--pz-font-mono);
  font-size: 11px;
}
.iwm-canvas__wrap {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 1rem;
  min-height: 300px;
  overflow: auto;
  touch-action: none;
  user-select: none;
  background-color: #f1f5f9;
  background-image:
    linear-gradient(45deg, #e2e8f0 25%, transparent 25%),
    linear-gradient(-45deg, #e2e8f0 25%, transparent 25%),
    linear-gradient(45deg, transparent 75%, #e2e8f0 75%),
    linear-gradient(-45deg, transparent 75%, #e2e8f0 75%);
  background-size: 20px 20px;
  background-position:
    0 0,
    0 10px,
    10px -10px,
    -10px 0;
}
.iwm-canvas__el {
  display: block;
  max-width: 100%;
  height: auto;
  border-radius: 2px;
  box-shadow: 0 0 0 1px var(--pz-color-border);
  cursor: grab;
}
.iwm-canvas__el.is-dragging {
  cursor: grabbing;
}
.iwm-canvas__el.is-locked {
  cursor: default;
}
.iwm-drag-tip {
  position: absolute;
  right: 1.25rem;
  bottom: 1.25rem;
  padding: 0.2rem 0.55rem;
  border-radius: var(--pz-radius-full);
  background: rgba(15, 23, 42, 0.62);
  color: #fff;
  font-size: 11px;
  pointer-events: none;
}
.iwm-empty {
  padding: 3rem 0;
  color: var(--pz-color-text-tertiary);
  font-size: var(--pz-text-sm);
}

/* === 预览底部 === */
.iwm-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  flex-wrap: wrap;
  margin-top: 0.75rem;
}
.iwm-foot__info {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
  min-width: 0;
}
.iwm-foot__size {
  margin: 0;
  color: var(--pz-color-text-secondary);
  font-size: var(--pz-text-xs);
  line-height: 1.5;
}
.iwm-foot__format {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}
.iwm-foot__label {
  color: var(--pz-color-text-tertiary);
  font-size: 11px;
}
.iwm-foot__actions {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
}
.iwm-foot__actions button:disabled,
.iwm-editor__tools button:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

/* === 设置面板 === */
.iwm-settings {
  padding: 1rem;
  border-left: 1px solid var(--pz-color-border);
  background: var(--pz-color-surface);
}
.iwm-fieldset {
  display: block;
  min-width: 0;
  margin: 0;
  padding: 0;
  border: 0;
}
.iwm-fieldset:disabled {
  opacity: 0.6;
}
.iwm-tabs {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0.25rem;
  padding: 0.25rem;
  margin-bottom: 1rem;
  border-radius: var(--pz-radius-md);
  background: var(--pz-color-bg-tertiary);
}
.iwm-tab {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 0.3rem;
  padding: 0.4rem 0.25rem;
  border: 0;
  border-radius: var(--pz-radius-sm);
  background: transparent;
  color: var(--pz-color-text-secondary);
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-xs);
  font-weight: var(--pz-weight-medium);
  cursor: pointer;
  transition:
    background-color 0.15s ease,
    color 0.15s ease;
}
.iwm-tab[data-active='true'] {
  color: var(--pz-color-primary);
  background: var(--pz-color-surface);
  box-shadow: var(--pz-shadow-xs);
}
.iwm-group + .iwm-group {
  margin-top: 1.25rem;
  padding-top: 1.25rem;
  border-top: 1px solid var(--pz-color-border-light);
}
.iwm-group__title {
  margin: 0 0 0.6rem;
  font-size: var(--pz-text-sm);
  font-weight: var(--pz-weight-semibold);
  color: var(--pz-color-text-primary);
}
.iwm-field {
  margin-bottom: 0.75rem;
}
.iwm-field:last-child {
  margin-bottom: 0;
}
.iwm-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0.75rem;
  align-items: end;
}
.iwm-row--compact,
.iwm-row--switch {
  align-items: center;
  margin-bottom: 0.75rem;
}
.iwm-text-input {
  width: 100%;
}
.iwm-select {
  width: 100%;
  cursor: pointer;
}
.iwm-select--sm {
  width: auto;
  min-height: 30px;
  padding: 0.25rem 0.5rem;
  font-size: var(--pz-text-xs);
}
.iwm-range {
  width: 100%;
  accent-color: var(--pz-color-primary);
  cursor: pointer;
}
.iwm-range:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

/* === 面板内的标签与提示（与站内工具一致） === */
.pz-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  margin: 0 0 0.35rem;
  font-size: var(--pz-text-xs);
  font-weight: var(--pz-weight-medium);
  color: var(--pz-color-text-secondary);
}
.pz-hint {
  margin: 0.3rem 0 0;
  font-size: 11px;
  line-height: 1.5;
  color: var(--pz-color-text-tertiary);
}
.iwm-value {
  color: var(--pz-color-primary);
  font-family: var(--pz-font-mono);
  font-size: 11px;
  font-weight: var(--pz-weight-normal);
}

/* === 颜色 === */
.iwm-color {
  display: flex;
  align-items: center;
  gap: 0.4rem;
}
.iwm-color__input {
  width: 36px;
  height: 30px;
  padding: 2px;
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-md);
  background: var(--pz-color-surface);
  cursor: pointer;
}
.iwm-color__input--sm {
  width: 32px;
  height: 26px;
}
.iwm-swatches {
  display: flex;
  align-items: center;
  gap: 0.3rem;
}
.iwm-swatch {
  width: 20px;
  height: 20px;
  padding: 0;
  border: 1px solid var(--pz-color-border-strong);
  border-radius: var(--pz-radius-full);
  background: var(--iwm-swatch);
  cursor: pointer;
}
.iwm-swatch.is-active {
  outline: 2px solid var(--pz-color-primary);
  outline-offset: 2px;
}
.iwm-inline-color {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  font-size: var(--pz-text-xs);
  color: var(--pz-color-text-secondary);
}

/* === 开关 === */
.iwm-toggle {
  display: inline-flex;
  align-items: center;
  gap: 0.45rem;
  padding: 0.15rem 0;
  border: 0;
  background: transparent;
  color: var(--pz-color-text-secondary);
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-xs);
  cursor: pointer;
}
.iwm-toggle__track {
  position: relative;
  flex-shrink: 0;
  width: 34px;
  height: 18px;
  border-radius: var(--pz-radius-full);
  background: var(--pz-color-border-strong);
  transition: background-color 0.15s ease;
}
.iwm-toggle__knob {
  position: absolute;
  top: 2px;
  left: 2px;
  width: 14px;
  height: 14px;
  border-radius: 50%;
  background: #fff;
  box-shadow: var(--pz-shadow-xs);
  transition: transform 0.15s ease;
}
.iwm-toggle[aria-checked='true'] .iwm-toggle__track {
  background: var(--pz-color-primary);
}
.iwm-toggle[aria-checked='true'] .iwm-toggle__knob {
  transform: translateX(16px);
}
.iwm-toggle:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

/* === 九宫格位置 === */
.iwm-pos-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 0.35rem;
  padding: 0.4rem;
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-md);
  background: var(--pz-color-bg-secondary);
}
.iwm-pos {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 34px;
  padding: 4px;
  border: 1px solid transparent;
  border-radius: var(--pz-radius-sm);
  background: var(--pz-color-surface);
  cursor: pointer;
  transition:
    border-color 0.15s ease,
    background-color 0.15s ease;
}
.iwm-pos:hover {
  border-color: var(--pz-color-primary-border);
}
.iwm-pos[data-active='true'] {
  border-color: var(--pz-color-primary);
  background: var(--pz-color-primary-light);
}
.iwm-pos__dot {
  width: 8px;
  height: 8px;
  border-radius: 2px;
  background: var(--pz-color-text-tertiary);
  transition: background-color 0.15s ease;
}
.iwm-pos[data-active='true'] .iwm-pos__dot {
  background: var(--pz-color-primary);
}
.iwm-pos[data-pos^='top'] {
  align-items: flex-start;
}
.iwm-pos[data-pos^='bottom'] {
  align-items: flex-end;
}
.iwm-pos[data-pos$='left'] {
  justify-content: flex-start;
}
.iwm-pos[data-pos$='right'] {
  justify-content: flex-end;
}

/* === 水印图片上传 === */
.iwm-logo {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 96px;
  padding: 0.75rem;
  border: 2px dashed var(--pz-color-border-strong);
  border-radius: var(--pz-radius-md);
  background: var(--pz-color-bg-secondary);
  cursor: pointer;
  transition:
    border-color 0.15s ease,
    background-color 0.15s ease;
}
.iwm-logo:hover,
.iwm-logo.is-active {
  border-color: var(--pz-color-primary);
  background: var(--pz-color-primary-lightest);
}
.iwm-logo img {
  max-width: 100%;
  max-height: 72px;
  object-fit: contain;
}
.iwm-logo__placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.4rem;
  color: var(--pz-color-text-tertiary);
  font-size: var(--pz-text-xs);
  text-align: center;
}
.iwm-logo__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
}
.iwm-link {
  border: 0;
  background: transparent;
  padding: 0;
  color: var(--pz-color-primary);
  font-family: var(--pz-font-sans);
  font-size: 11px;
  cursor: pointer;
}
.iwm-warn {
  margin: 0.5rem 0 0;
  font-size: 11px;
  line-height: 1.5;
  color: var(--pz-state-warning);
}

/* === 提示条与汇总 === */
.iwm-hint-box {
  display: flex;
  align-items: flex-start;
  gap: 0.35rem;
  margin-top: 0.75rem;
  color: var(--pz-color-text-tertiary);
  font-size: 11px;
  line-height: 1.5;
}
.iwm-hint-box svg {
  flex-shrink: 0;
  margin-top: 0.05rem;
}
.iwm-summary {
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
  margin-top: 1.25rem;
  padding: 0.75rem;
  border: 1px solid var(--pz-color-border-light);
  border-radius: var(--pz-radius-md);
  background: var(--pz-color-bg-secondary);
}
.iwm-summary > div {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  font-size: 11px;
}
.iwm-summary span {
  color: var(--pz-color-text-tertiary);
}
.iwm-summary strong {
  color: var(--pz-color-text-primary);
  font-family: var(--pz-font-mono);
  font-size: 11px;
  font-weight: var(--pz-weight-medium);
  text-align: right;
}

/* === 响应式 === */
@media (max-width: 1023px) {
  .iwm-settings {
    border-left: 0;
    border-top: 1px solid var(--pz-color-border);
  }
}
@media (max-width: 767px) {
  .iwm-editor__head {
    align-items: flex-start;
    flex-direction: column;
  }
  .iwm-editor__main {
    padding: 0.75rem;
  }
  .iwm-canvas__wrap {
    min-height: 220px;
  }
  .iwm-foot {
    align-items: stretch;
    flex-direction: column;
  }
  .iwm-foot__actions {
    justify-content: stretch;
  }
  .iwm-foot__actions button {
    flex: 1;
    justify-content: center;
  }
  .iwm-file {
    flex-wrap: wrap;
  }
}
@media (prefers-reduced-motion: reduce) {
  .iwm-dropzone,
  .iwm-tab,
  .iwm-toggle__track,
  .iwm-toggle__knob,
  .iwm-pos,
  .iwm-logo {
    transition: none;
  }
}
</style>
