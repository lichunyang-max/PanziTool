<script setup lang="ts">
/**
 * ImageWatermarkRemoverTool.vue - 图片去水印工具
 *
 * 参考实现（Python + OpenCV）：
 *   - 后端 OpenCV inpaint（Telea / Navier-Stokes）做专业图像修复
 *   - 一键扫描全图，自动识别四角、中央及重复出现的常见文字水印
 *   - 手动涂抹蒙版修复任意位置水印
 *
 * 视觉与配色对齐站内主题变量（--pz-*），整体网站风格保持不变。
 *
 * 接口：
 *   POST /api/v1/watermark/auto-inpaint  （一键去水印）
 *   POST /api/v1/watermark/inpaint       （按涂抹蒙版去水印）
 *
 * 事件上报：
 *   - 开始去水印 → tool_use
 *   - 下载图片 → download
 */
import {
  Brush,
  Check,
  Download,
  Eraser,
  Image as ImageIcon,
  Info,
  RotateCcw,
  Scan,
  ShieldCheck,
  Undo2,
  Upload,
  Wand2,
} from 'lucide-vue-next'
import { formatFileSize } from '~/utils/tools/image'

interface RectOp {
  type: 'rect'
  x: number
  y: number
  w: number
  h: number
}

interface StrokeOp {
  type: 'stroke'
  size: number
  points: { x: number; y: number }[]
}

type Operation = RectOp | StrokeOp
type PaintMode = 'brush' | 'rect'
type InpaintMethod = 'telea' | 'ns'
type OutputFormat = 'png' | 'jpeg' | 'webp'

const props = withDefaults(defineProps<{ slug?: string }>(), { slug: '' })

const route = useRoute()
const { reportEvent } = useAnalytics()

const effectiveSlug = computed(
  () => props.slug || (route.params.slug as string) || 'image-watermark-remover',
)

// === 常量 ===
const MAX_FILE_SIZE = 25 * 1024 * 1024
const MAX_DIMENSION = 2000
const ACCEPTED_TYPES = ['image/jpeg', 'image/png', 'image/webp']

// === 状态 ===
const mode = ref<PaintMode>('brush')
const brushSize = ref(36)
const radius = ref(6)
const method = ref<InpaintMethod>('telea')
const format = ref<OutputFormat>('png')
const quality = ref(0.92)
const outputName = ref('image-no-watermark')

const operations = ref<Operation[]>([])
const redoStack = ref<Operation[]>([])
const processing = ref(false)
const processed = ref(false)
const compare = ref(false)
const compareValue = ref(50)

const imageLoaded = ref(false)
const imageWidth = ref(0)
const imageHeight = ref(0)
const imageName = ref('')
const imageSize = ref(0)
const thumbUrl = ref('')
const errorMsg = ref('')
const dragover = ref(false)

/** 画布显示尺寸（CSS 像素） */
const displayWidth = ref(0)
const displayHeight = ref(0)

/** 后端返回的处理结果图 URL */
const resultUrl = ref('')

// === 模板引用 ===
const fileInputRef = ref<HTMLInputElement | null>(null)
const stageRef = ref<HTMLDivElement | null>(null)
const frameRef = ref<HTMLDivElement | null>(null)
const originalRef = ref<HTMLCanvasElement | null>(null)
const compareRef = ref<HTMLCanvasElement | null>(null)
const maskRef = ref<HTMLCanvasElement | null>(null)

// === 离屏画布 ===
let sourceCanvas: HTMLCanvasElement | null = null
let sourceImageBlob: Blob | null = null
let drawing = false
let currentOp: Operation | null = null

// === 计算属性 ===
const brushSizeText = computed(() => `${brushSize.value} px`)
const radiusText = computed(() => `${radius.value}`)
const qualityText = computed(() => `${Math.round(quality.value * 100)}%`)
const isQualityDisabled = computed(() => format.value === 'png')
const sizeText = computed(() =>
  imageWidth.value ? `${imageWidth.value} × ${imageHeight.value}` : '—',
)
const maskCountText = computed(() => `${operations.value.length} 处`)
const processStateText = computed(() => {
  if (processing.value) return '处理中…'
  if (processed.value) return '已完成'
  return '待处理'
})
const canvasStatusText = computed(() => {
  if (!imageLoaded.value) return '请先上传图片'
  if (processing.value) return '正在调用 OpenCV 修复…'
  if (processed.value) return '处理完成，可对比或下载'
  if (operations.value.length > 0) return `已标记 ${operations.value.length} 处水印区域`
  return '用画笔或矩形覆盖水印区域'
})
const canProcessManual = computed(() => imageLoaded.value && operations.value.length > 0 && !processing.value)
const canProcessAuto = computed(() => imageLoaded.value && !processing.value)

const modeHint = computed(() => {
  if (mode.value === 'brush') return '画笔涂抹：按住拖动覆盖水印文字，可多次涂抹。'
  return '矩形框选：拖动鼠标框选矩形水印区域。'
})

// === 文件上传 ===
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
  if (file) loadFile(file)
}

function onFileChange(e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  if (file) loadFile(file)
  input.value = ''
}

function loadFile(file: File) {
  errorMsg.value = ''
  if (!ACCEPTED_TYPES.includes(file.type)) {
    errorMsg.value = '仅支持 JPG / PNG / WEBP 格式。'
    return
  }
  if (file.size > MAX_FILE_SIZE) {
    errorMsg.value = `图片大小不能超过 ${MAX_FILE_SIZE / 1024 / 1024}MB。`
    return
  }
  sourceImageBlob = file
  imageName.value = file.name
  imageSize.value = file.size

  const reader = new FileReader()
  reader.onload = () => {
    const img = new Image()
    img.onload = async () => {
      let { naturalWidth: w, naturalHeight: h } = img
      const scale = Math.min(1, MAX_DIMENSION / Math.max(w, h))
      w = Math.round(w * scale)
      h = Math.round(h * scale)
      imageWidth.value = w
      imageHeight.value = h

      sourceCanvas = document.createElement('canvas')
      sourceCanvas.width = w
      sourceCanvas.height = h
      const sctx = sourceCanvas.getContext('2d')
      if (sctx) sctx.drawImage(img, 0, 0, w, h)

      thumbUrl.value = reader.result as string
      resetOps()
      processed.value = false
      resultUrl.value = ''

      // 先让画布挂载，再同步尺寸并绘制（否则此时 ref 仍为空）
      imageLoaded.value = true
      await nextTick()
      syncCanvases()
      fitDisplay()
    }
    img.onerror = () => {
      errorMsg.value = '图片加载失败，请重试。'
    }
    img.src = reader.result as string
  }
  reader.readAsDataURL(file)
}

/** 同步原图/对比画布尺寸并绘制，同时重置蒙版画布 */
function syncCanvases() {
  if (!sourceCanvas) return
  const w = sourceCanvas.width
  const h = sourceCanvas.height
  for (const el of [originalRef.value, compareRef.value]) {
    if (!el) continue
    if (el.width !== w || el.height !== h) {
      el.width = w
      el.height = h
    }
    const ctx = el.getContext('2d')
    if (ctx) {
      ctx.clearRect(0, 0, w, h)
      ctx.drawImage(sourceCanvas, 0, 0)
    }
  }
  const m = maskRef.value
  if (m) {
    if (m.width !== w || m.height !== h) {
      m.width = w
      m.height = h
    }
    redrawMask()
  }
}

// 处理结果出现/撤销时，基础画布会重新挂载，需要重新绘制
watch([processed, imageLoaded], async () => {
  await nextTick()
  syncCanvases()
})

function removeImage() {
  imageLoaded.value = false
  imageWidth.value = 0
  imageHeight.value = 0
  imageName.value = ''
  imageSize.value = 0
  thumbUrl.value = ''
  sourceImageBlob = null
  sourceCanvas = null
  resetOps()
  processed.value = false
  resultUrl.value = ''
}

function loadSample() {
  // 生成一张示例图（带模拟水印），供用户直接体验
  const w = 900
  const h = 560
  const canvas = document.createElement('canvas')
  canvas.width = w
  canvas.height = h
  const ctx = canvas.getContext('2d')
  if (!ctx) return

  // 渐变背景 + 随机色块，模拟复杂背景
  const grad = ctx.createLinearGradient(0, 0, w, h)
  grad.addColorStop(0, '#1e3a8a')
  grad.addColorStop(0.5, '#7c3aed')
  grad.addColorStop(1, '#db2777')
  ctx.fillStyle = grad
  ctx.fillRect(0, 0, w, h)
  for (let i = 0; i < 40; i++) {
    ctx.fillStyle = `rgba(255,255,255,${0.04 + Math.random() * 0.08})`
    ctx.beginPath()
    ctx.arc(Math.random() * w, Math.random() * h, 20 + Math.random() * 80, 0, Math.PI * 2)
    ctx.fill()
  }
  // 模拟水印文字
  ctx.font = 'bold 28px sans-serif'
  ctx.fillStyle = 'rgba(255,255,255,0.85)'
  ctx.fillText('@示例水印 Example', w - 320, h - 32)
  ctx.fillStyle = 'rgba(255,255,255,0.7)'
  ctx.font = 'bold 22px sans-serif'
  ctx.fillText('盘子工具站', 24, 44)

  canvas.toBlob((blob) => {
    if (!blob) return
    const file = new File([blob], 'sample-watermark.png', { type: 'image/png' })
    loadFile(file)
  }, 'image/png')
}

// === 适配显示尺寸 ===
function fitDisplay() {
  if (!frameRef.value || !stageRef.value || !imageWidth.value) return
  const stage = stageRef.value
  const availW = stage.clientWidth - 32
  const availH = stage.clientHeight - 32
  const scale = Math.min(availW / imageWidth.value, availH / imageHeight.value, 1)
  displayWidth.value = Math.round(imageWidth.value * scale)
  displayHeight.value = Math.round(imageHeight.value * scale)
}

// === 坐标转换：显示坐标 → 图像坐标 ===
function toImageCoords(clientX: number, clientY: number) {
  const frame = frameRef.value
  if (!frame) return { x: 0, y: 0 }
  const rect = frame.getBoundingClientRect()
  const x = ((clientX - rect.left) / rect.width) * imageWidth.value
  const y = ((clientY - rect.top) / rect.height) * imageHeight.value
  return {
    x: Math.max(0, Math.min(imageWidth.value, x)),
    y: Math.max(0, Math.min(imageHeight.value, y)),
  }
}

// === 蒙版重绘 ===
function redrawMask() {
  const m = maskRef.value
  if (!m) return
  const ctx = m.getContext('2d')
  if (!ctx) return
  ctx.clearRect(0, 0, m.width, m.height)
  for (const op of operations.value) {
    if (op.type === 'stroke') {
      if (op.points.length < 1) continue
      ctx.strokeStyle = 'rgba(244, 63, 94, 0.55)'
      ctx.fillStyle = 'rgba(244, 63, 94, 0.55)'
      ctx.lineWidth = op.size
      ctx.lineCap = 'round'
      ctx.lineJoin = 'round'
      if (op.points.length === 1) {
        const p = op.points[0]
        ctx.beginPath()
        ctx.arc(p.x, p.y, op.size / 2, 0, Math.PI * 2)
        ctx.fill()
      } else {
        ctx.beginPath()
        ctx.moveTo(op.points[0].x, op.points[0].y)
        for (let i = 1; i < op.points.length; i++) {
          ctx.lineTo(op.points[i].x, op.points[i].y)
        }
        ctx.stroke()
      }
    } else {
      ctx.fillStyle = 'rgba(244, 63, 94, 0.4)'
      ctx.strokeStyle = 'rgba(244, 63, 94, 0.9)'
      ctx.lineWidth = 1.5
      ctx.fillRect(op.x, op.y, op.w, op.h)
      ctx.strokeRect(op.x, op.y, op.w, op.h)
    }
  }
}

// === 绘制交互 ===
function setMode(next: PaintMode) {
  mode.value = next
}

function onPointerDown(e: PointerEvent) {
  if (!imageLoaded.value || processing.value) return
  if (e.target instanceof HTMLCanvasElement) {
    e.preventDefault()
  }
  const { x, y } = toImageCoords(e.clientX, e.clientY)
  drawing = true
  if (mode.value === 'brush') {
    currentOp = { type: 'stroke', size: brushSize.value, points: [{ x, y }] }
  } else {
    currentOp = { type: 'rect', x, y, w: 0, h: 0 }
  }
  operations.value.push(currentOp as Operation)
  redoStack.value = []
}

function onPointerMove(e: PointerEvent) {
  if (!drawing || !currentOp) return
  const { x, y } = toImageCoords(e.clientX, e.clientY)
  if (currentOp.type === 'stroke') {
    currentOp.points.push({ x, y })
  } else {
    const start = operations.value[operations.value.length - 1] as RectOp
    start.w = x - start.x
    start.h = y - start.y
  }
  redrawMask()
}

function onPointerUp() {
  drawing = false
  if (currentOp && currentOp.type === 'rect') {
    const r = currentOp as RectOp
    if (r.w < 0) {
      r.x += r.w
      r.w = -r.w
    }
    if (r.h < 0) {
      r.y += r.h
      r.h = -r.h
    }
    // 过滤过小的矩形
    if (r.w < 4 || r.h < 4) {
      operations.value.pop()
    }
  }
  currentOp = null
  redrawMask()
}

function undo() {
  const op = operations.value.pop()
  if (op) redoStack.value.push(op)
  redrawMask()
}
function redo() {
  const op = redoStack.value.pop()
  if (op) operations.value.push(op)
  redrawMask()
}
function resetOps() {
  operations.value = []
  redoStack.value = []
  redrawMask()
}

// === 调用后端 OpenCV 接口 ===
function buildMaskBlob(): Promise<Blob | null> {
  return new Promise((resolve) => {
    const m = maskRef.value
    if (!m) return resolve(null)
    // 将蒙版 canvas 转为二值（任何不透明像素→白）
    const w = m.width
    const h = m.height
    const ctx = m.getContext('2d')
    if (!ctx) return resolve(null)
    const src = ctx.getImageData(0, 0, w, h).data
    const bin = document.createElement('canvas')
    bin.width = w
    bin.height = h
    const bctx = bin.getContext('2d')
    if (!bctx) return resolve(null)
    const out = bctx.createImageData(w, h)
    let has = false
    for (let i = 0; i < src.length; i += 4) {
      const marked = src[i + 3] > 8
      const v = marked ? 255 : 0
      out.data[i] = v
      out.data[i + 1] = v
      out.data[i + 2] = v
      out.data[i + 3] = 255
      if (marked) has = true
    }
    if (!has) return resolve(null)
    bctx.putImageData(out, 0, 0)
    bin.toBlob((b) => resolve(b), 'image/png')
  })
}

async function runInpaint(endpoint: string, form: FormData) {
  if (processing.value) return
  errorMsg.value = ''
  processing.value = true
  processed.value = false
  try {
    const blob = await $fetch<Blob>(endpoint, {
      method: 'POST',
      body: form,
      responseType: 'blob',
    })
    if (resultUrl.value) URL.revokeObjectURL(resultUrl.value)
    resultUrl.value = URL.createObjectURL(blob)
    processed.value = true
    compare.value = false
    reportEvent('tool_use', effectiveSlug.value)
  } catch (err: unknown) {
    let msg = '处理失败，请重试。'
    if (err instanceof Error) {
      // 尝试解析后端返回的业务错误
      const anyErr = err as {
        data?: unknown
        response?: { _data?: unknown }
      }
      let data: { message?: string; detail?: string } | undefined
      const raw = anyErr.data ?? anyErr.response?._data
      if (raw instanceof Blob) {
        try {
          const text = await raw.text()
          data = JSON.parse(text)
        } catch { /* ignore */ }
      } else if (raw && typeof raw === 'object') {
        data = raw as { message?: string; detail?: string }
      }
      if (data?.message) msg = data.message
      else if (data?.detail) msg = data.detail
      else if (err.message.includes('Failed to fetch')) msg = '无法连接后端服务，请确认后端已启动。'
      else msg = err.message
    }
    errorMsg.value = msg
  } finally {
    processing.value = false
  }
}

/** 一键去水印：自动扫描全图多个位置的常见文字水印 */
async function autoRemove() {
  if (!sourceImageBlob || !canProcessAuto.value) return
  const form = new FormData()
  form.append('image', sourceImageBlob, imageName.value || 'image.png')
  form.append('radius', String(radius.value))
  form.append('method', method.value)
  await runInpaint('/api/v1/watermark/auto-inpaint', form)
}

/** 按涂抹蒙版去水印 */
async function processImage() {
  if (!sourceImageBlob || !canProcessManual.value) {
    errorMsg.value = '请先用画笔或矩形标记水印区域。'
    return
  }
  const maskBlob = await buildMaskBlob()
  if (!maskBlob) {
    errorMsg.value = '请先在图片上涂抹需要去除的水印区域。'
    return
  }
  const form = new FormData()
  form.append('image', sourceImageBlob, imageName.value || 'image.png')
  form.append('mask', maskBlob, 'mask.png')
  form.append('radius', String(radius.value))
  form.append('method', method.value)
  await runInpaint('/api/v1/watermark/inpaint', form)
}

function invalidateResult() {
  if (resultUrl.value) {
    URL.revokeObjectURL(resultUrl.value)
    resultUrl.value = ''
  }
  processed.value = false
  compare.value = false
}

function toggleCompare() {
  if (!processed.value) {
    errorMsg.value = '请先完成去水印处理，再对比原图。'
    return
  }
  errorMsg.value = ''
  compare.value = !compare.value
}

// === 下载 ===
function sanitize(name: string): string {
  return (name || 'image-no-watermark').replace(/[\\/:*?"<>|]/g, '-')
}

function downloadImage() {
  if (!resultUrl.value || !processed.value) {
    errorMsg.value = '请先完成去水印处理。'
    return
  }
  // 后端返回 PNG，按用户选择的格式重新编码
  const img = new Image()
  img.onload = () => {
    const out = document.createElement('canvas')
    out.width = img.naturalWidth
    out.height = img.naturalHeight
    const ctx = out.getContext('2d')
    if (!ctx) return
    if (format.value === 'jpeg') {
      ctx.fillStyle = '#ffffff'
      ctx.fillRect(0, 0, out.width, out.height)
    }
    ctx.drawImage(img, 0, 0)
    const mime = `image/${format.value}`
    const ext = format.value === 'jpeg' ? 'jpg' : format.value
    out.toBlob(
      (blob) => {
        if (!blob) {
          errorMsg.value = '导出失败，请重试。'
          return
        }
        const url = URL.createObjectURL(blob)
        const link = document.createElement('a')
        link.href = url
        link.download = `${sanitize(outputName.value)}.${ext}`
        document.body.appendChild(link)
        link.click()
        link.remove()
        setTimeout(() => URL.revokeObjectURL(url), 1000)
        reportEvent('download', effectiveSlug.value)
      },
      mime,
      quality.value,
    )
  }
  img.src = resultUrl.value
}

// === 窗口尺寸变化 ===
let resizeTimer: ReturnType<typeof setTimeout> | null = null
function onWindowResize() {
  if (!imageLoaded.value) return
  if (resizeTimer) clearTimeout(resizeTimer)
  resizeTimer = setTimeout(() => fitDisplay(), 150)
}

onMounted(() => {
  if (import.meta.client) window.addEventListener('resize', onWindowResize)
  loadSample()
})

onUnmounted(() => {
  if (import.meta.client) {
    window.removeEventListener('resize', onWindowResize)
    if (resizeTimer) clearTimeout(resizeTimer)
  }
  if (resultUrl.value) URL.revokeObjectURL(resultUrl.value)
})
</script>

<template>
  <div>
    <!-- 1. 隐私提示 -->
    <div class="wm-privacy pz-card">
      <ShieldCheck class="wm-privacy__icon" aria-hidden="true" />
      <p>
        图片将上传至本站后端由 OpenCV 处理后立即返回，处理结果不会被存储。请确保你有权处理图片中的水印内容。
      </p>
    </div>

    <!-- 2. 上传区 -->
    <section class="pz-card p-4 mb-4" aria-labelledby="wm-upload-title">
      <div class="flex items-center justify-between gap-3 mb-3 flex-wrap">
        <div class="flex items-center gap-2">
          <ImageIcon
            class="w-[18px] h-[18px]"
            style="color: var(--pz-color-primary)"
            aria-hidden="true"
          />
          <h2
            id="wm-upload-title"
            class="text-base font-semibold"
            style="color: var(--pz-color-text-primary)"
          >
            上传图片
          </h2>
        </div>
        <button type="button" class="pz-btn-secondary" @click="loadSample">
          试用示例
        </button>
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
        class="wm-dropzone"
        :class="{ 'wm-dropzone--active': dragover }"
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
        <div class="wm-dropzone__icon">
          <Upload class="w-[26px] h-[26px]" aria-hidden="true" />
        </div>
        <p class="wm-dropzone__title">拖拽图片到此处，或点击选择文件</p>
        <p class="wm-dropzone__hint">支持 JPG / PNG / WEBP，单张最大 25MB</p>
      </div>

      <div v-else class="wm-file-info">
        <img :src="thumbUrl" alt="已上传图片缩略图">
        <div class="min-w-0 flex-1">
          <p class="wm-file-info__name">{{ imageName }}</p>
          <p class="wm-file-info__meta">
            {{ imageWidth }} × {{ imageHeight }} px
            <template v-if="imageSize"> · {{ formatFileSize(imageSize) }}</template>
          </p>
        </div>
        <span class="wm-local-badge">OpenCV 处理</span>
        <button type="button" class="pz-btn-secondary" @click="removeImage">
          移除
        </button>
      </div>

      <p v-if="errorMsg" class="wm-error" role="alert">{{ errorMsg }}</p>
    </section>

    <!-- 3. 去水印工作区 -->
    <section class="pz-card wm-editor" aria-labelledby="wm-editor-title">
      <div class="wm-editor__head">
        <div>
          <h2
            id="wm-editor-title"
            class="text-base font-semibold"
            style="color: var(--pz-color-text-primary)"
          >
            去水印工作区
          </h2>
          <p class="wm-editor__sub">
            一键扫描全图多处水印，或手动涂抹后调用 OpenCV 修复
          </p>
        </div>
        <div class="flex items-center gap-2 flex-wrap">
          <button
            type="button"
            class="pz-btn-secondary"
            :disabled="operations.length === 0"
            @click="undo"
          >
            <Undo2 class="w-4 h-4" aria-hidden="true" />
            撤销
          </button>
          <button
            type="button"
            class="pz-btn-secondary"
            :disabled="operations.length === 0"
            @click="resetOps"
          >
            <RotateCcw class="w-4 h-4" aria-hidden="true" />
            重置
          </button>
        </div>
      </div>

      <div class="wm-editor__body">
        <div class="wm-editor__main">
          <!-- 工具栏 -->
          <div class="wm-toolbar" role="toolbar" aria-label="去水印工具">
            <button
              type="button"
              class="wm-tool"
              :data-active="mode === 'brush'"
              title="画笔涂抹"
              @click="setMode('brush')"
            >
              <Brush class="w-[16px] h-[16px]" aria-hidden="true" />
              <span>画笔涂抹</span>
            </button>
            <button
              type="button"
              class="wm-tool"
              :data-active="mode === 'rect'"
              title="矩形框选"
              @click="setMode('rect')"
            >
              <Eraser class="w-[16px] h-[16px]" aria-hidden="true" />
              <span>矩形框选</span>
            </button>
          </div>

          <!-- 画布 -->
          <div class="wm-canvas">
            <div class="wm-canvas__topbar">
              <span>{{ canvasStatusText }}</span>
              <div class="flex items-center gap-2">
                <button
                  type="button"
                  class="wm-mini-btn"
                  :data-active="compare"
                  @click="toggleCompare"
                >
                  对比原图
                </button>
                <span class="wm-zoom">适应窗口</span>
              </div>
            </div>

            <div
              ref="stageRef"
              class="wm-stage"
              @pointerdown="onPointerDown"
              @pointermove="onPointerMove"
              @pointerup="onPointerUp"
              @pointercancel="onPointerUp"
            >
              <div
                v-if="imageLoaded"
                ref="frameRef"
                class="wm-frame"
                :style="{ width: `${displayWidth}px`, height: `${displayHeight}px` }"
              >
                <!-- 处理结果层 -->
                <img
                  v-if="processed && resultUrl"
                  :src="resultUrl"
                  class="wm-layer"
                  alt="处理后的图片"
                  draggable="false"
                >
                <canvas
                  v-else
                  ref="originalRef"
                  class="wm-layer"
                  aria-label="原图"
                />
                <!-- 原图对比层 -->
                <canvas
                  ref="compareRef"
                  class="wm-layer wm-layer--original"
                  :style="{ display: compare ? 'block' : 'none', clipPath: compare ? `inset(0 0 0 ${compareValue}%)` : '' }"
                  aria-label="原图"
                />
                <!-- 蒙版层 -->
                <canvas
                  ref="maskRef"
                  class="wm-layer wm-layer--mask"
                  :style="{ display: compare ? 'none' : 'block' }"
                  aria-label="水印选区"
                />
                <div
                  v-if="compare"
                  class="wm-compare-line"
                  :style="{ left: `${compareValue}%` }"
                >
                  <span />
                </div>
              </div>
              <div v-else class="wm-empty">请先上传图片或试用示例</div>
            </div>

            <div v-if="compare" class="wm-compare-control">
              <span>处理后</span>
              <input
                v-model.number="compareValue"
                type="range"
                min="0"
                max="100"
                aria-label="原图对比位置"
              >
              <span>原图</span>
            </div>
          </div>

          <div class="wm-actions">
            <div class="wm-hint">
              <Info class="w-[15px] h-[15px]" aria-hidden="true" />
              <span>{{ modeHint }}</span>
            </div>
            <div class="flex items-center gap-2 flex-wrap">
              <button
                type="button"
                class="pz-btn-secondary"
                :disabled="!canProcessAuto"
                @click="autoRemove"
              >
                <Wand2 class="w-4 h-4" aria-hidden="true" />
                一键去水印
              </button>
              <button
                type="button"
                class="pz-btn-primary"
                :disabled="!canProcessManual"
                @click="processImage"
              >
                <Check class="w-4 h-4" aria-hidden="true" />
                按涂抹去水印
              </button>
            </div>
          </div>
        </div>

        <!-- 右侧设置 -->
        <aside class="wm-settings" aria-label="去水印设置">
          <div class="wm-setting-group">
            <h3>选区设置</h3>
            <label class="wm-setting-label" for="wm-brush-size">
              画笔大小 <span>{{ brushSizeText }}</span>
            </label>
            <input
              id="wm-brush-size"
              v-model.number="brushSize"
              type="range"
              min="8"
              max="120"
            >
            <label class="wm-setting-label" for="wm-radius">
              修复采样半径 <span>{{ radiusText }}</span>
            </label>
            <input
              id="wm-radius"
              v-model.number="radius"
              type="range"
              min="1"
              max="20"
            >
            <span class="wm-setting-label">修复算法</span>
            <div
              class="wm-format-group wm-format-group--two"
              role="group"
              aria-label="修复算法"
            >
              <button
                type="button"
                title="Telea 算法：速度快，适合大多数水印"
                :data-active="method === 'telea'"
                @click="method = 'telea'"
              >
                Telea · 快速
              </button>
              <button
                type="button"
                title="Navier-Stokes 算法：更平滑，适合大区域"
                :data-active="method === 'ns'"
                @click="method = 'ns'"
              >
                NS · 平滑
              </button>
            </div>
          </div>

          <div class="wm-setting-group">
            <h3>输出设置</h3>
            <div class="wm-format-group" role="group" aria-label="输出格式">
              <button
                type="button"
                :data-active="format === 'png'"
                @click="format = 'png'"
              >
                PNG
              </button>
              <button
                type="button"
                :data-active="format === 'jpeg'"
                @click="format = 'jpeg'"
              >
                JPG
              </button>
              <button
                type="button"
                :data-active="format === 'webp'"
                @click="format = 'webp'"
              >
                WEBP
              </button>
            </div>
            <label
              class="wm-setting-label wm-setting-label--quality"
              :class="{ 'is-disabled': isQualityDisabled }"
              for="wm-quality"
            >
              图片质量 <span>{{ qualityText }}</span>
            </label>
            <input
              id="wm-quality"
              v-model.number="quality"
              type="range"
              min="0.4"
              max="1"
              step="0.01"
              :disabled="isQualityDisabled"
            >
            <label class="wm-setting-label" for="wm-output-name">
              文件名称
            </label>
            <input
              id="wm-output-name"
              v-model="outputName"
              class="wm-text-input"
              type="text"
              maxlength="80"
            >
          </div>

          <div class="wm-summary">
            <div><span>图片尺寸</span><strong>{{ sizeText }}</strong></div>
            <div><span>已选区域</span><strong>{{ maskCountText }}</strong></div>
            <div><span>处理状态</span><strong>{{ processStateText }}</strong></div>
          </div>

          <button
            type="button"
            class="pz-btn-primary wm-download"
            :disabled="!processed"
            @click="downloadImage"
          >
            <Download class="w-4 h-4" aria-hidden="true" />
            下载图片
          </button>
          <p class="wm-download-tip">处理完成后可下载，原图与蒙版仅用于本次处理</p>
        </aside>
      </div>
    </section>
  </div>
</template>

<style scoped>
/* === 隐私提示 === */
.wm-privacy {
  display: flex;
  align-items: flex-start;
  gap: 0.625rem;
  padding: 0.875rem 1rem;
  margin-bottom: 1rem;
  color: var(--pz-state-info);
  background-color: var(--pz-state-info-bg);
  border-color: var(--pz-state-info-border);
}
.wm-privacy__icon {
  flex-shrink: 0;
  width: 18px;
  height: 18px;
  margin-top: 0.1rem;
}
.wm-privacy p {
  margin: 0;
  color: var(--pz-color-text-primary);
  font-size: var(--pz-text-sm);
  line-height: 1.55;
}

/* === 上传区 === */
.wm-dropzone {
  border: 2px dashed var(--pz-color-border-strong);
  border-radius: var(--pz-radius-lg);
  padding: 2rem 1.5rem;
  text-align: center;
  cursor: pointer;
  background-color: var(--pz-color-bg-secondary);
  transition:
    border-color 0.15s ease,
    background-color 0.15s ease;
}
.wm-dropzone:hover,
.wm-dropzone--active {
  border-color: var(--pz-color-primary);
  background-color: var(--pz-color-primary-lightest);
}
.wm-dropzone__icon {
  width: 52px;
  height: 52px;
  margin: 0 auto 0.625rem;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 14px;
  background: var(--pz-color-primary-light);
  color: var(--pz-color-primary);
}
.wm-dropzone__title {
  margin: 0;
  font-size: var(--pz-text-sm);
  font-weight: var(--pz-weight-medium);
  color: var(--pz-color-text-primary);
}
.wm-dropzone__hint {
  margin: 0.25rem 0 0;
  font-size: var(--pz-text-xs);
  color: var(--pz-color-text-tertiary);
}

.wm-file-info {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  padding: 0.75rem;
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-md);
  background: var(--pz-color-bg-secondary);
}
.wm-file-info img {
  width: 52px;
  height: 52px;
  object-fit: cover;
  border-radius: var(--pz-radius-md);
  border: 1px solid var(--pz-color-border);
  background: #fff;
}
.wm-file-info__name {
  margin: 0;
  font-size: var(--pz-text-sm);
  font-weight: var(--pz-weight-medium);
  color: var(--pz-color-text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.wm-file-info__meta {
  margin: 0.15rem 0 0;
  font-size: var(--pz-text-xs);
  color: var(--pz-color-text-tertiary);
}
.wm-local-badge {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  padding: 0.2rem 0.55rem;
  border-radius: var(--pz-radius-full);
  background: var(--pz-state-success-bg);
  color: var(--pz-state-success);
  border: 1px solid var(--pz-state-success-border);
  font-size: 11px;
  font-weight: 600;
}
.wm-error {
  margin: 0.75rem 0 0;
  font-size: var(--pz-text-sm);
  color: var(--pz-state-error);
}

/* === 编辑器 === */
.wm-editor {
  padding: 0;
  overflow: hidden;
  margin-bottom: 1rem;
}
.wm-editor__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding: 0.875rem 1rem;
  border-bottom: 1px solid var(--pz-color-border);
  background: var(--pz-color-surface);
}
.wm-editor__sub {
  margin: 0.15rem 0 0;
  font-size: var(--pz-text-xs);
  color: var(--pz-color-text-tertiary);
}
.wm-editor__body {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
}
@media (min-width: 1024px) {
  .wm-editor__body {
    grid-template-columns: minmax(0, 1fr) 272px;
  }
}
.wm-editor__main {
  min-width: 0;
  padding: 1rem;
  background: var(--pz-color-bg-secondary);
}

/* === 工具栏 === */
.wm-toolbar {
  display: flex;
  align-items: center;
  gap: 0.375rem;
  flex-wrap: wrap;
  margin-bottom: 0.75rem;
}
.wm-tool {
  display: inline-flex;
  align-items: center;
  gap: 0.375rem;
  padding: 0.45rem 0.7rem;
  border-radius: var(--pz-radius-md);
  border: 1px solid var(--pz-color-border);
  background: var(--pz-color-surface);
  color: var(--pz-color-text-secondary);
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-xs);
  font-weight: var(--pz-weight-medium);
  cursor: pointer;
  transition: all 0.15s ease;
}
.wm-tool:hover {
  color: var(--pz-color-primary);
  border-color: var(--pz-color-primary-border);
  background: var(--pz-color-primary-lightest);
}
.wm-tool[data-active='true'] {
  color: #fff;
  background: var(--pz-color-primary);
  border-color: var(--pz-color-primary);
}

/* === 画布 === */
.wm-canvas {
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-lg);
  overflow: hidden;
  background: var(--pz-color-surface);
}
.wm-canvas__topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 0.5rem 0.75rem;
  border-bottom: 1px solid var(--pz-color-border);
  color: var(--pz-color-text-secondary);
  font-size: var(--pz-text-xs);
}
.wm-mini-btn {
  padding: 0.25rem 0.55rem;
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-md);
  color: var(--pz-color-text-secondary);
  background: var(--pz-color-surface);
  font-family: var(--pz-font-sans);
  font-size: 11px;
  cursor: pointer;
}
.wm-mini-btn:hover,
.wm-mini-btn[data-active='true'] {
  color: var(--pz-color-primary);
  border-color: var(--pz-color-primary-border);
  background: var(--pz-color-primary-lightest);
}
.wm-zoom {
  color: var(--pz-color-text-tertiary);
  font-family: var(--pz-font-mono);
  font-size: 11px;
}
.wm-stage {
  position: relative;
  height: 460px;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  touch-action: none;
  user-select: none;
  background-color: #f1f5f9;
  background-image:
    linear-gradient(45deg, #e2e8f0 25%, transparent 25%),
    linear-gradient(-45deg, #e2e8f0 25%, transparent 25%),
    linear-gradient(45deg, transparent 75%, #e2e8f0 75%),
    linear-gradient(-45deg, transparent 75%, #e2e8f0 75%);
  background-size: 20px 20px;
  background-position: 0 0, 0 10px, 10px -10px, -10px 0;
}
@media (max-width: 767px) {
  .wm-stage {
    height: 300px;
  }
}
.wm-frame {
  position: relative;
  box-shadow: 0 0 0 1px var(--pz-color-border);
}
.wm-layer {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  display: block;
}
.wm-layer--original {
  z-index: 2;
  pointer-events: none;
}
.wm-layer--mask {
  z-index: 3;
  pointer-events: none;
}
.wm-empty {
  color: var(--pz-color-text-tertiary);
  font-size: var(--pz-text-sm);
}
.wm-compare-line {
  position: absolute;
  top: 0;
  bottom: 0;
  z-index: 4;
  width: 2px;
  background: #fff;
  box-shadow: 0 0 0 1px rgba(15, 23, 42, 0.18);
  pointer-events: none;
}
.wm-compare-line span {
  position: absolute;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  width: 30px;
  height: 30px;
  border-radius: 50%;
  background: #fff;
  border: 1px solid rgba(15, 23, 42, 0.12);
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.18);
}
.wm-compare-line span::before,
.wm-compare-line span::after {
  content: '';
  position: absolute;
  top: 10px;
  width: 6px;
  height: 6px;
  border-top: 2px solid var(--pz-color-primary);
  border-left: 2px solid var(--pz-color-primary);
}
.wm-compare-line span::before {
  left: 7px;
  transform: rotate(-45deg);
}
.wm-compare-line span::after {
  right: 7px;
  transform: rotate(135deg);
}
.wm-compare-control {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  padding: 0.5rem 0.75rem;
  border-top: 1px solid var(--pz-color-border);
  color: var(--pz-color-text-tertiary);
  font-size: 11px;
}
.wm-compare-control input {
  flex: 1;
  accent-color: var(--pz-color-primary);
}

/* === 底部操作 === */
.wm-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  margin-top: 0.75rem;
}
.wm-hint {
  display: flex;
  align-items: flex-start;
  gap: 0.375rem;
  color: var(--pz-color-text-tertiary);
  font-size: 11px;
  line-height: 1.5;
}
.wm-hint svg {
  flex-shrink: 0;
  margin-top: 0.05rem;
}

/* === 设置面板 === */
.wm-settings {
  padding: 1rem;
  border-left: 1px solid var(--pz-color-border);
  background: var(--pz-color-surface);
}
.wm-setting-group + .wm-setting-group {
  margin-top: 1.25rem;
  padding-top: 1.25rem;
  border-top: 1px solid var(--pz-color-border-light);
}
.wm-setting-group h3 {
  margin: 0 0 0.75rem;
  color: var(--pz-color-text-primary);
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-sm);
  font-weight: var(--pz-weight-semibold);
}
.wm-setting-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  margin: 0.75rem 0 0.35rem;
  color: var(--pz-color-text-secondary);
  font-size: var(--pz-text-xs);
}
.wm-setting-label span {
  color: var(--pz-color-primary);
  font-family: var(--pz-font-mono);
  font-size: 11px;
}
.wm-setting-label.is-disabled {
  opacity: 0.5;
}
.wm-settings input[type='range'] {
  width: 100%;
  accent-color: var(--pz-color-primary);
  cursor: pointer;
}
.wm-settings input[type='range']:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}
.wm-format-group {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 0.375rem;
}
.wm-format-group--two {
  grid-template-columns: repeat(2, 1fr);
}
.wm-format-group--three {
  grid-template-columns: repeat(3, 1fr);
}
.wm-format-group button {
  padding: 0.4rem 0.25rem;
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-md);
  color: var(--pz-color-text-secondary);
  background: var(--pz-color-surface);
  font-family: var(--pz-font-sans);
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
}
.wm-format-group button:hover,
.wm-format-group button[data-active='true'] {
  color: var(--pz-color-primary);
  border-color: var(--pz-color-primary-border);
  background: var(--pz-color-primary-lightest);
}
.wm-text-input {
  width: 100%;
  padding: 0.45rem 0.6rem;
  border: 1px solid var(--pz-color-border);
  border-radius: var(--pz-radius-md);
  background: var(--pz-color-surface);
  color: var(--pz-color-text-primary);
  font-family: var(--pz-font-sans);
  font-size: var(--pz-text-xs);
  outline: none;
}
.wm-text-input:focus {
  border-color: var(--pz-color-primary);
  box-shadow: 0 0 0 3px var(--pz-color-primary-lighter);
}
.wm-summary {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
  margin: 1.25rem 0;
  padding: 0.75rem;
  border-radius: var(--pz-radius-md);
  background: var(--pz-color-bg-secondary);
  border: 1px solid var(--pz-color-border-light);
}
.wm-summary > div {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  font-size: 11px;
}
.wm-summary span {
  color: var(--pz-color-text-tertiary);
}
.wm-summary strong {
  color: var(--pz-color-text-primary);
  font-family: var(--pz-font-mono);
  font-size: 11px;
  font-weight: 500;
  text-align: right;
}
.wm-download {
  width: 100%;
  justify-content: center;
}
.wm-download:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
.wm-download-tip {
  margin: 0.5rem 0 0;
  color: var(--pz-color-text-tertiary);
  font-size: 10px;
  line-height: 1.5;
  text-align: center;
}

/* === 响应式 === */
@media (max-width: 1023px) {
  .wm-settings {
    border-left: 0;
    border-top: 1px solid var(--pz-color-border);
  }
}
@media (max-width: 767px) {
  .wm-editor__head {
    align-items: flex-start;
    flex-direction: column;
  }
  .wm-editor__main {
    padding: 0.75rem;
  }
  .wm-actions {
    align-items: stretch;
    flex-direction: column;
  }
  .wm-actions .pz-btn-primary,
  .wm-actions .pz-btn-secondary {
    width: 100%;
    justify-content: center;
  }
  .wm-file-info {
    flex-wrap: wrap;
  }
}
@media (prefers-reduced-motion: reduce) {
  .wm-tool,
  .wm-dropzone {
    transition: none;
  }
}
</style>
