<template>
  <div class="chart-container">
    <Bar :data="chartData" :options="chartOptions" />
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { Bar } from 'vue-chartjs'
import {
  Chart as ChartJS,
  CategoryScale,
  LinearScale,
  BarElement,
  Title,
  Tooltip,
  Legend
} from 'chart.js'

ChartJS.register(CategoryScale, LinearScale, BarElement, Title, Tooltip, Legend)

const props = defineProps({
  transactions: {
    type: Array,
    default: () => []
  }
})

// Helper to extract computed hex/rgba values from :root
function getThemeColor(variableName, fallback) {
  if (typeof window === 'undefined') return fallback
  return getComputedStyle(document.documentElement).getPropertyValue(variableName).trim() || fallback
}

const chartData = computed(() => {
  const txs = props.transactions || []

  const totalInflow = txs
    .filter((t) => t.type?.toLowerCase() === 'income')
    .reduce((sum, t) => sum + (Number(t.amount) || 0), 0)

  const totalOutflow = txs
    .filter((t) => t.type?.toLowerCase() === 'expense')
    .reduce((sum, t) => sum + (Number(t.amount) || 0), 0)

  const netSavings = Math.max(0, totalInflow - totalOutflow)

  // Resolve CSS variables into color strings Chart.js can render
  const inflowColor = getThemeColor('--chart-inflow', '#10B981')
  const outflowColor = getThemeColor('--chart-outflow', '#EF4444')
  const savedColor = getThemeColor('--chart-saved', '#14213D')

  return {
    labels: ['Total Inflow', 'Total Outflow', 'Net Saved'],
    datasets: [
      {
        label: 'Cash Flow ($)',
        backgroundColor: [inflowColor, outflowColor, savedColor],
        borderRadius: 6,
        data: [
          Number(totalInflow.toFixed(2)),
          Number(totalOutflow.toFixed(2)),
          Number(netSavings.toFixed(2))
        ]
      }
    ]
  }
})

const chartOptions = {
  responsive: true,
  maintainAspectRatio: false,
  plugins: {
    legend: {
      display: false
    },
    tooltip: {
      callbacks: {
        label(context) {
          const val = Number(context.raw || 0)
          return ` $${val.toLocaleString('en-US', { minimumFractionDigits: 2 })}`
        }
      }
    }
  },
  scales: {
    y: {
      beginAtZero: true,
      ticks: {
        callback(val) {
          return `$${val.toLocaleString('en-US')}`
        }
      },
      grid: {
        color: 'rgba(0, 0, 0, 0.05)'
      }
    },
    x: {
      grid: {
        display: false
      }
    }
  }
}
</script>

<style scoped>
.chart-container {
  position: relative;
  height: 250px;
  width: 100%;
}
</style>