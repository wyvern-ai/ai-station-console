import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ArcoVue from '@arco-design/web-vue'
import ArcoVueIcon from '@arco-design/web-vue/es/icon'
import '@arco-design/web-vue/dist/arco.css'
import './styles/global.css'

import App from './App.vue'
import router from './router'

/**
 * 阻止 Arco Design 弹窗（select/dropdown 等）打开时页面内容区跟着滚动。
 *
 * Arco 用 v-show 控制弹窗（display:none 切换，元素始终在 DOM），
 * 无法用 MutationObserver 追踪开关状态，改为实时检查（带短缓存）。
 * 有可见弹窗时，阻止来自 #app 内部（内容区）的 wheel 默认行为。
 */
let _popupCache = false
let _popupCacheTs = 0
function hasVisibleArcoPopup(): boolean {
  const now = performance.now()
  if (now - _popupCacheTs < 50) return _popupCache
  _popupCacheTs = now
  // 只看 body 直接子元素（teleport 目标），排除 #app 本身
  // 用 offsetHeight > 0 判断"真正渲染可见"，比 getComputedStyle 更可靠
  for (const el of Array.from(document.body.children) as HTMLElement[]) {
    if (el.id === 'app') continue
    const cls = el.className
    if (typeof cls !== 'string') continue
    // 找 arco 弹窗包装层（arco-trigger-popup）或下拉内容层
    if (
      cls.includes('arco-trigger-popup') ||
      cls.includes('arco-select-dropdown') ||
      cls.includes('arco-dropdown-menu')
    ) {
      // offsetHeight > 0 表示元素实际占用了渲染空间（display:none 时为 0）
      if (el.offsetHeight > 0) return (_popupCache = true)
      // 也检查直接子元素，应对外层包装不隐藏但内容隐藏的情况
      for (const child of Array.from(el.children) as HTMLElement[]) {
        if (child.offsetHeight > 0) return (_popupCache = true)
      }
    }
  }
  return (_popupCache = false)
}

document.addEventListener(
  'wheel',
  (e: WheelEvent) => {
    if (!hasVisibleArcoPopup()) return
    const appRoot = document.getElementById('app')
    if (appRoot && appRoot.contains(e.target as Node)) e.preventDefault()
  },
  { passive: false },
)

const app = createApp(App)

app.use(createPinia())
app.use(router)
app.use(ArcoVue)
app.use(ArcoVueIcon)

app.mount('#app')
