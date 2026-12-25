import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus, { ElMessage } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
import './styles/main.css'
import './styles/admin.css'
import App from './App.vue'
import router from './router'
import { useAuthStore } from './stores/auth'

const app = createApp(App)
const pinia = createPinia()
app.use(pinia)
app.use(router)
app.use(ElementPlus, { locale: zhCn })
useAuthStore(pinia).bindAuthEvents()
window.addEventListener('gusu:toast', (event) => {
  const detail = event.detail || {}
  if (detail.message) ElMessage({ type: detail.type || 'info', message: detail.message, grouping: true })
})
app.mount('#app')
