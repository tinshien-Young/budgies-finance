<template>
  <div class="chart-container">
    <Line :data="chartData" :options="chartOptions" />
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { Line } from 'vue-chartjs'
import {
  Chart as ChartJS,
  CategoryScale,
  LinearScale,
  PointElement,
  LineElement,
  Title,
  Tooltip,
  Legend,
  Filler
} from 'chart.js'

ChartJS.register(
  CategoryScale,
  LinearScale,
  PointElement,
  LineElement,
  Title,
  Tooltip,
  Legend,
  Filler
)

const props = defineProps({
  accounts: {
    type: Array,
    default: () => []
  },
  transactions: {
    type: Array,
    default: () => []
  },
  budget: {
    type: Object,
    default: null
  }
})

const chartData = computed(() => {
  // Current total balance across all accounts
  const currentNetWorth = (props.accounts || []).reduce(
    (sum, a) => sum + (Number(a.balance) || 0),
    0
  )

  // Generate the last 6 months (oldest to newest)
  const months = []
  const now = new Date()

  for (let i = 5; i >= 0; i--) {
    const d = new Date(now.getFullYear(), now.getMonth() - i, 1)
    months.push({
      key: `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`,
      label: d.toLocaleDateString('en-US', { month: 'short' }),
      netDelta: 0
    })
  }

  // Calculate monthly cash flow (income minus expense)
  for (const tx of props.transactions || []) {
    const txDate = tx.date ? new Date(tx.date) : null
    if (!txDate || isNaN(txDate.getTime())) continue

    const key = `${txDate.getFullYear()}-${String(txDate.getMonth() + 1).padStart(2, '0')}`
    const match = months.find((m) => m.key === key)
    if (match) {
      const amount = Number(tx.amount || 0)
      if (tx.type?.toLowerCase() === 'income') {
        match.netDelta += amount
      } else {
        match.netDelta -= amount
      }
    }
  }

  // Reconstruct balances walking backward from current month
  const trajectory = new Array(months.length)
  let rolling = currentNetWorth

  for (let i = months.length - 1; i >= 0; i--) {
    trajectory[i] = Number(Math.max(0, rolling).toFixed(2))
    rolling -= months[i].netDelta
  }

  return {
    labels: months.map((m) => m.label),
    datasets: [
      {
        label: 'Net Worth ($)',
        backgroundColor: 'rgba(20, 33, 61, 0.08)',
        borderColor: '#14213D',
        borderWidth: 2.5,
        pointBackgroundColor: '#FCA311',
        pointBorderColor: '#14213D',
        pointRadius: 4,
        fill: true,
        tension: 0.35,
        data: trajectory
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
          return ` Net Worth: $${val.toLocaleString('en-US', { minimumFractionDigits: 2 })}`
        }
      }
    }
  },
  scales: {
    y: {
      beginAtZero: false,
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