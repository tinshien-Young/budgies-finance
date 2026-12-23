import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import { useAuthStore } from '../stores/auth'
import CategoryManagementView from '../views/CategoryManagementView.vue'
import TransactionsView from '../views/TransactionsView.vue'
import BudgetDetailView from '../views/BudgetDetailView.vue'

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean
    // 'app' -> render the left sidebar shell instead of the top navbar
    layout?: 'app'
  }
}

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      name: 'home',
      component: HomeView,
    },
    {
      path: '/register',
      name: 'register',
      component: () => import('../views/RegisterView.vue'),
    },
    {
      path: '/login',
      name: 'login',
      component: () => import('../views/LoginView.vue'),
    },
    {
      path: '/dashboard',
      name: 'dashboard',
      component: () => import('../views/DashboardView.vue'),
      meta: {
        requiresAuth: true,
        layout: 'app',
      },
    },
    {
      path: '/assistant',
      name: 'assistant',
      component: () => import('../views/AssistantView.vue'),
      meta: { requiresAuth: true, layout: 'app' },
    },
    {
      path: '/goals',
      name: 'goals',
      component: () => import('../views/GoalsView.vue'),
      meta: { requiresAuth: true, layout: 'app' },
    },
    {
      path: '/accounts',
      name: 'accounts',
      component: () => import('../views/AccountsView.vue'),
      meta: {
        requiresAuth: true,
        layout: 'app',
      },
    },
    {
      path: '/alerts',
      name: 'alerts',
      component: () => import('../views/AlertsView.vue'),
      meta: {
       // requiresAuth: true,
        layout: 'app',
      },
    },
    {
      path: '/transactions',
      name: 'transactions',
      component: TransactionsView,
      meta: {
        requiresAuth: true,
        layout: 'app',
      },
    },
    {
      path: '/categories',
      name: 'categories',
      component: CategoryManagementView,
      meta: {
        requiresAuth: true,
        layout: 'app',
      },
    },
    {
      path: '/profile',
      name: 'profile',
      component: () => import('../views/ProfileView.vue'),
      meta: {
        requiresAuth: true,
        layout: 'app',
      },
    },
    {
      path: '/about',
      name: 'about',
      component: () => import('../views/AboutView.vue'),
    },
    {
      path: '/budget',
      name: 'budget',
      component: BudgetDetailView,
      meta: {
        requiresAuth: true,
        layout: 'app',
      },
    },
  ],
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()

  if (!auth.checkedSession) {
    await auth.loadCurrentUser()
  }

  if (to.meta.requiresAuth && !auth.loggedIn) {
    return {
      path: '/login',
      query: {
        redirect: to.fullPath,
      },
    }
  }
})

export default router
