<template>
  <div class="pie-wrapper">
    <!-- Mode Toggle: Expenses / Income / All -->
    <div class="segmented" role="group" aria-label="Chart category type">
      <button
        type="button"
        :class="['seg-btn', { active: activeMode === 'expense' }]"
        @click="activeMode = 'expense'"
      >
        Expenses
      </button>
      <button
        type="button"
        :class="['seg-btn', { active: activeMode === 'income' }]"
        @click="activeMode = 'income'"
      >
        Income
      </button>
      <button
        type="button"
        :class="['seg-btn', { active: activeMode === 'all' }]"
        @click="activeMode = 'all'"
      >
        Both
      </button>
    </div>

    <!-- Chart Canvas Viewport -->
    <div class="chart-container">
      <Pie :data="chartData" :options="chartOptions" />
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { Pie } from 'vue-chartjs'
import {
  Chart as ChartJS,
  ArcElement,
  Tooltip,
  Legend
} from 'chart.js'

ChartJS.register(ArcElement, Tooltip, Legend)

const props = defineProps({
  transactions: {
    type: Array,
    default: () => []
  },
  categories: {
    type: Array,
    default: () => []
  }
})

const activeMode = ref('expense')

// Auto-switch to income if there are no expenses but income exists
watch(
  () => props.transactions,
  (txs) => {
    if (!txs || txs.length === 0) return
    const hasExpenses = txs.some((t) => t.type?.toLowerCase() === 'expense')
    const hasIncome = txs.some((t) => t.type?.toLowerCase() === 'income')

    if (!hasExpenses && hasIncome && activeMode.value === 'expense') {
      activeMode.value = 'income'
    }
  },
  { immediate: true }
)


const categoricalPalette = [
  '#3B5998', // brand navy, lifted to the categorical lightness band
  '#D97706', // brand orange, darkened for contrast
  '#0D9488', // teal
  '#E11D48', // rose
  '#0369A1', // sky
  '#15803D'  // green
]

const expensePalette = categoricalPalette
const incomePalette = categoricalPalette
const combinedPalette = categoricalPalette

const chartData = computed(() => {
  const allTxs = props.transactions || []

  // Filter transactions based on active toggle mode
  const filteredTxs = allTxs.filter((t) => {
    const type = t.type?.toLowerCase()
    if (activeMode.value === 'all') return true
    return type === activeMode.value
  })

  // Empty state handling
  if (filteredTxs.length === 0) {
    const emptyLabel =
      activeMode.value === 'expense'
        ? 'No Expenses Recorded'
        : activeMode.value === 'income'
        ? 'No Income Recorded'
        : 'No Transactions'

    return {
      labels: [emptyLabel],
      datasets: [
        {
          backgroundColor: ['#E5E7EB'],
          borderColor: ['#D1D5DB'],
          borderWidth: 1,
          data: [1]
        }
      ]
    }
  }

  // Create quick lookup for category names from IDs
  const categoryMap = new Map()
  for (const cat of props.categories || []) {
    categoryMap.set(cat.id, cat.name)
  }

  // Aggregate amounts by category
  const totals = {}
  for (const tx of filteredTxs) {
    const baseName =
      tx.categoryName || categoryMap.get(tx.categoryId) || 'Uncategorized'

    // If viewing both, tag the category with its flow direction
    const label =
      activeMode.value === 'all'
        ? `${baseName} (${tx.type?.toLowerCase() === 'income' ? 'Inflow' : 'Outflow'})`
        : baseName

    totals[label] = (totals[label] || 0) + Number(tx.amount || 0)
  }

  const labels = Object.keys(totals)
  const data = Object.values(totals)

  const activePalette =
    activeMode.value === 'expense'
      ? expensePalette
      : activeMode.value === 'income'
      ? incomePalette
      : combinedPalette

  const colors = labels.map((_, i) => activePalette[i % activePalette.length])

  return {
    labels,
    datasets: [
      {
        backgroundColor: colors,
        borderColor: '#FFFFFF',
        borderWidth: 2,
        data
      }
    ]
  }
})

const chartOptions = {
  responsive: true,
  maintainAspectRatio: false,
  plugins: {
    legend: {
      position: 'bottom',
      labels: {
        boxWidth: 12,
        padding: 10,
        font: {
          family: 'inherit',
          size: 11
        }
      }
    },
    tooltip: {
      callbacks: {
        label(context) {
          const val = Number(context.raw || 0)
          const total = context.dataset.data.reduce((a, b) => a + b, 0)
          const pct = total > 0 ? ((val / total) * 100).toFixed(1) : '0.0'
          return ` ${context.label}: $${val.toLocaleString('en-US', {
            minimumFractionDigits: 2,
            maximumFractionDigits: 2
          })} (${pct}%)`
        }
      }
    }
  }
}
</script>

<style scoped>
.pie-wrapper {
  display: flex;
  flex-direction: column;
  align-items: center;
  height: 100%;
  width: 100%;
  gap: 12px;
}


.chart-container {
  position: relative;
  height: 230px;
  width: 100%;
  max-width: 280px;
  margin-inline: auto;
}
</style>