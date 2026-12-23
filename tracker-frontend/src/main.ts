import './assets/global.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'
import {
  Chart,
  ArcElement,
  BarElement,
  LineElement,
  PointElement,
  CategoryScale,
  LinearScale,
  Tooltip,
  Legend,
  Filler,
} from 'chart.js'

import App from './App.vue'
import router from './router'
import { vReveal } from './directives/reveal'

// Register Chart.js elements & plugins before configuring defaults
Chart.register(
  ArcElement,
  BarElement,
  LineElement,
  PointElement,
  CategoryScale,
  LinearScale,
  Tooltip,
  Legend,
  Filler,
)

// Minimalist global Chart.js defaults for clean, consistent visualizations
Chart.defaults.font.family = "'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif"
Chart.defaults.font.size = 12
Chart.defaults.color = '#64748B'

if (Chart.defaults.elements?.bar) {
  Chart.defaults.elements.bar.borderRadius = 6
}
if (Chart.defaults.elements?.line) {
  Chart.defaults.elements.line.tension = 0.35
  Chart.defaults.elements.line.borderWidth = 2
}
if (Chart.defaults.elements?.point) {
  Chart.defaults.elements.point.radius = 2
  Chart.defaults.elements.point.hoverRadius = 5
}
if (Chart.defaults.elements?.arc) {
  Chart.defaults.elements.arc.borderWidth = 2
  Chart.defaults.elements.arc.borderColor = '#FFFFFF'
}
if (Chart.defaults.plugins?.legend?.labels) {
  Chart.defaults.plugins.legend.labels.boxWidth = 10
  Chart.defaults.plugins.legend.labels.usePointStyle = true
}
if (Chart.defaults.plugins?.tooltip) {
  Chart.defaults.plugins.tooltip.backgroundColor = '#0F172A'
  Chart.defaults.plugins.tooltip.padding = 10
  Chart.defaults.plugins.tooltip.cornerRadius = 8
}

const app = createApp(App)

app.use(createPinia())
app.use(router)
app.directive('reveal', vReveal)

app.mount('#app')