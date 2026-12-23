<template>
  <!-- Mobile-only sticky bar (hamburger + brand) -->
  <header class="mobilebar">
    <button
      type="button"
      class="btn-icon btn-icon-sm hamburger-btn"
      aria-label="Open navigation menu"
      :aria-expanded="ui.sidebarMobileOpen"
      aria-controls="app-sidebar"
      @click="ui.openMobileSidebar()"
    >
      <IconMenu class="icon" />
    </button>

    <RouterLink to="/dashboard" class="mobilebar-brand" aria-label="Budgies dashboard">
      <img src="../assets/icons/logo-budgies.svg" alt="Budgies" />
    </RouterLink>

    <AppAlertBell />
  </header>

  <!-- Backdrop for mobile drawer -->
  <Transition name="fade">
    <div
      v-if="ui.sidebarMobileOpen"
      class="backdrop"
      aria-hidden="true"
      @click="ui.closeMobileSidebar()"
    />
  </Transition>

  <!-- Sidebar Shell -->
  <aside
    id="app-sidebar"
    class="sidebar"
    :class="{ collapsed: ui.sidebarCollapsed, 'mobile-open': ui.sidebarMobileOpen }"
  >
    <!-- Header: Logo & Collapse Trigger -->
    <div class="sidebar-head">
      <RouterLink to="/dashboard" class="brand-link" aria-label="Budgies dashboard">
        <IconBudgiesMark v-if="ui.sidebarCollapsed" class="brand-mark" />
        <div v-else class="brand-full">
          <img src="../assets/icons/logo-budgies.svg" alt="Budgies" class="brand-lockup" />
          <span class="version-chip">v2.4</span>
        </div>
      </RouterLink>

      <button
        type="button"
        class="btn-icon btn-icon-sm collapse-toggle"
        :aria-label="ui.sidebarCollapsed ? 'Expand sidebar' : 'Collapse sidebar'"
        :title="ui.sidebarCollapsed ? 'Expand (Ctrl+B)' : 'Collapse (Ctrl+B)'"
        @click="ui.toggleSidebarCollapsed()"
      >
        <IconChevron class="icon chevron" :class="{ flipped: ui.sidebarCollapsed }" />
      </button>

      <button
        type="button"
        class="btn-icon btn-icon-sm close-toggle"
        aria-label="Close menu"
        @click="ui.closeMobileSidebar()"
      >
        <IconClose class="icon" />
      </button>
    </div>

    <!-- Navigation Spine -->
    <nav class="sidebar-nav" aria-label="Primary Navigation">
      <!-- Telemetry & Workspace -->
      <div class="nav-group-label" v-if="!ui.sidebarCollapsed">Workspace</div>

      <RouterLink
        to="/dashboard"
        class="nav-item"
        :title="ui.sidebarCollapsed ? 'Dashboard' : undefined"
        @click="ui.closeMobileSidebar()"
      >
        <div class="icon-wrap">
          <IconDashboard class="icon" />
        </div>
        <span class="nav-label">Dashboard</span>
        <span class="active-pip" aria-hidden="true"></span>
      </RouterLink>

      <RouterLink
        to="/transactions"
        class="nav-item"
        :title="ui.sidebarCollapsed ? 'Transactions' : undefined"
        @click="ui.closeMobileSidebar()"
      >
        <div class="icon-wrap">
          <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M7 16V4m0 0L3 8m4-4l4 4m6 4v12m0 0l4-4m-4 4l-4-4"/>
          </svg>
        </div>
        <span class="nav-label">Transactions</span>
        <span class="active-pip" aria-hidden="true"></span>
      </RouterLink>

      <div class="nav-divider" v-if="ui.sidebarCollapsed"></div>

      <!-- Planning & Rules -->
      <div class="nav-group-label" v-if="!ui.sidebarCollapsed">Allocation</div>

      <RouterLink
        to="/budget"
        class="nav-item"
        :title="ui.sidebarCollapsed ? 'Budget Limits' : undefined"
        @click="ui.closeMobileSidebar()"
      >
        <div class="icon-wrap">
          <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M21.21 15.89A10 10 0 1 1 8 2.83"/>
            <path d="M22 12A10 10 0 0 0 12 2v10z"/>
          </svg>
        </div>
        <span class="nav-label">Budget & Limits</span>
        <span class="active-pip" aria-hidden="true"></span>
      </RouterLink>

      <RouterLink
        to="/assistant"
        class="nav-item"
        :title="ui.sidebarCollapsed ? 'Ask Budgies' : undefined"
        @click="ui.closeMobileSidebar()"
      >
        <div class="icon-wrap"><svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M12 3 9.5 9.5 3 12l6.5 2.5L12 21l2.5-6.5L21 12l-6.5-2.5L12 3Z"/></svg></div>
        <span class="nav-label">Ask Budgies</span>
        <span class="active-pip" aria-hidden="true"></span>
      </RouterLink>

      <RouterLink
        to="/goals"
        class="nav-item"
        :title="ui.sidebarCollapsed ? 'Savings Goals' : undefined"
        @click="ui.closeMobileSidebar()"
      >
        <div class="icon-wrap">
          <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
            <circle cx="12" cy="12" r="9" />
            <circle cx="12" cy="12" r="5" />
            <circle cx="12" cy="12" r="1" />
          </svg>
        </div>
        <span class="nav-label">Savings Goals</span>
        <span class="active-pip" aria-hidden="true"></span>
      </RouterLink>

      <RouterLink
        to="/categories"
        class="nav-item"
        :title="ui.sidebarCollapsed ? 'Categories' : undefined"
        @click="ui.closeMobileSidebar()"
      >
        <div class="icon-wrap">
          <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <rect x="3" y="3" width="7" height="7" rx="1.5"/>
            <rect x="14" y="3" width="7" height="7" rx="1.5"/>
            <rect x="14" y="14" width="7" height="7" rx="1.5"/>
            <rect x="3" y="14" width="7" height="7" rx="1.5"/>
          </svg>
        </div>
        <span class="nav-label">Categories</span>
        <span class="active-pip" aria-hidden="true"></span>
      </RouterLink>

      <RouterLink
        to="/accounts"
        class="nav-item"
        :title="ui.sidebarCollapsed ? 'Accounts' : undefined"
        @click="ui.closeMobileSidebar()"
      >
        <div class="icon-wrap">
          <IconWallet class="icon" />
        </div>
        <span class="nav-label">Accounts</span>
        <span class="active-pip" aria-hidden="true"></span>
      </RouterLink>
    </nav>

    <!-- Footer: Account & Session -->
    <div class="sidebar-foot">
      <AppAlertBell variant="rail" class="rail-bell" />

      <!-- Authenticated User Card -->
      <RouterLink
        v-if="auth.user"
        to="/profile"
        class="user-profile-widget"
        :title="ui.sidebarCollapsed ? 'Profile Settings' : undefined"
        @click="ui.closeMobileSidebar()"
      >
        <div class="avatar-ring">
          <span class="avatar-text">{{ initials }}</span>
          <span class="status-indicator"></span>
        </div>

        <div class="user-info">
          <span class="user-name">{{ auth.user?.name || 'Authorized User' }}</span>
          <span class="user-role">Personal Tier</span>
        </div>

        <IconChevron class="chev-icon" />
      </RouterLink>

      <!-- Sign Out Button -->
      <button
        type="button"
        class="logout-btn"
        :title="ui.sidebarCollapsed ? 'Sign out' : undefined"
        @click="handleLogout"
      >
        <div class="icon-wrap">
          <IconLogout class="icon" />
        </div>
        <span class="nav-label">Sign Out</span>
      </button>
    </div>
  </aside>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { useUiStore } from '../stores/ui'
import AppAlertBell from './AppAlertBell.vue'
import IconBudgiesMark from './icons/IconBudgiesMark.vue'
import IconChevron from './icons/IconChevron.vue'
import IconClose from './icons/IconClose.vue'
import IconDashboard from './icons/IconDashboard.vue'
import IconLogout from './icons/IconLogout.vue'
import IconMenu from './icons/IconMenu.vue'
import IconWallet from './icons/IconWallet.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const ui = useUiStore()

const initials = computed(() => {
  const name = auth.user?.name?.trim() ?? ''
  if (name) {
    const parts = name.split(/\s+/)
    const first = parts[0]?.[0] ?? ''
    const last = parts.length > 1 ? parts[parts.length - 1]?.[0] ?? '' : ''
    return (first + last).toUpperCase()
  }
  return (auth.user?.email?.[0] ?? '?').toUpperCase()
})

watch(() => route.fullPath, () => ui.closeMobileSidebar())

watch(
  () => ui.sidebarMobileOpen,
  (open) => {
    document.body.style.overflow = open ? 'hidden' : ''
  },
)

function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape' && ui.sidebarMobileOpen) {
    ui.closeMobileSidebar()
  }
}

onMounted(() => {
  window.addEventListener('keydown', onKeydown)
})
onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
  document.body.style.overflow = ''
})

async function handleLogout() {
  await auth.logout()
  router.push('/login')
}
</script>

<style scoped>
/* Sidebar Core Chassis */
.sidebar {
  position: fixed;
  inset: 0 auto 0 0;
  z-index: var(--z-sidebar);
  display: flex;
  flex-direction: column;
  width: var(--sidebar-width);
  padding: var(--space-md) var(--space-sm);
  background: var(--surface-color);
  border-right: 1px solid var(--border-color);
  box-shadow: 2px 0 16px rgba(20, 33, 61, 0.03);
  transition:
    width 0.24s cubic-bezier(0.16, 1, 0.3, 1),
    transform 0.24s cubic-bezier(0.16, 1, 0.3, 1),
    padding 0.24s ease;
}

.sidebar.collapsed {
  width: var(--sidebar-width-collapsed);
  padding-inline: 10px;
}

/* Sidebar Header*/
.sidebar-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-xs);
  min-height: 48px;
  padding: 0 4px var(--space-sm);
  margin-bottom: var(--space-xs);
  border-bottom: 1px solid var(--border-color);
}

.brand-link {
  display: inline-flex;
  align-items: center;
  text-decoration: none;
  min-width: 0;
}

.brand-full {
  display: flex;
  align-items: center;
  gap: 8px;
}

.brand-lockup {
  display: block;
  height: 34px;
  width: auto;
}

.version-chip {
  font-size: var(--text-xs);
  font-weight: var(--weight-semibold);
  padding: 2px 5px;
  border-radius: var(--radius-sm);
  background: var(--hover-subtle);
  color: var(--brand-navy);
  border: 1px solid var(--border-color);
}

.brand-mark {
  display: block;
  width: 32px;
  height: 36px;
  margin: 0 auto;
}

.sidebar.collapsed .sidebar-head {
  flex-direction: column;
  padding-inline: 0;
  gap: 8px;
}

.chevron {
  transition: transform var(--transition-fast);
}

.chevron.flipped {
  transform: rotate(180deg);
}

.close-toggle {
  display: none;
}

/*  Navigation Spine */
.sidebar-nav {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 4px;
  overflow-y: auto;
  overflow-x: hidden;
  padding-top: var(--space-xs);
}

.nav-group-label {
  font-size: var(--text-xs);
  font-weight: var(--weight-semibold);
  color: var(--text-muted);
  padding: 10px 12px 4px;
}

.nav-divider {
  height: 1px;
  background: var(--border-color);
  margin: 8px 6px;
}

.nav-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 9px 12px;
  color: var(--text-muted);
  font-weight: var(--weight-semibold);
  font-size: var(--text-md);
  text-decoration: none;
  background: transparent;
  border-radius: var(--radius-md);
  border: 1px solid transparent;
  transition:
    background-color var(--transition-fast),
    color var(--transition-fast),
    border-color var(--transition-fast),
    transform var(--transition-fast);
}

.icon-wrap {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  flex-shrink: 0;
}

.icon {
  width: 19px;
  height: 19px;
  transition: stroke var(--transition-fast);
}

.nav-label {
  white-space: nowrap;
  letter-spacing: -0.01em;
}

.active-pip {
  position: absolute;
  right: 12px;
  width: 6px;
  height: 6px;
  border-radius: var(--radius-full);
  background: var(--primary);
  opacity: 0;
  transform: scale(0.4);
  transition: all var(--transition-fast);
}

.nav-item:hover {
  background: var(--hover-subtle);
  color: var(--text-main);
}

.nav-item.router-link-active {
  color: var(--text-main);
  background: var(--selected-surface);
}

.nav-item.router-link-active .icon {
  stroke-width: 2.3;
}

.nav-item.router-link-active .active-pip {
  opacity: 1;
  transform: scale(1);
}

/* Sidebar Footer & Profile */
.sidebar-foot {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-top: var(--space-sm);
  margin-top: var(--space-xs);
  border-top: 1px solid var(--border-color);
}

.user-profile-widget {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px;
  background: var(--hover-subtle);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  text-decoration: none;
  transition: all var(--transition-fast);
}

.user-profile-widget:hover {
  border-color: var(--border-strong);
  background: var(--surface-color);
}

.user-profile-widget.router-link-active {
  border-color: var(--border-strong);
}

.avatar-ring {
  position: relative;
  flex-shrink: 0;
}

.avatar-text {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  color: var(--text-inverse);
  background: var(--accent);
  border-radius: var(--radius-full);
  font-size: var(--text-base);
  font-weight: var(--weight-bold);
}

.status-indicator {
  position: absolute;
  bottom: 0;
  right: 0;
  width: 8px;
  height: 8px;
  border-radius: var(--radius-full);
  background: var(--success);
  border: 2px solid var(--surface-color);
}

.user-info {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
}

.user-name {
  color: var(--text-main);
  font-weight: var(--weight-semibold);
  font-size: var(--text-base);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-role {
  color: var(--text-muted);
  font-size: var(--text-xs);
  font-weight: var(--weight-medium);
}

.chev-icon {
  width: 14px;
  height: 14px;
  color: var(--text-muted);
  transform: rotate(180deg);
}

.logout-btn {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 8px 12px;
  color: var(--text-muted);
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  font: inherit;
  font-size: var(--text-md);
  font-weight: var(--weight-semibold);
  cursor: pointer;
  transition: all var(--transition-fast);
}

.logout-btn:hover {
  color: var(--danger-strong);
  background: var(--danger-surface);
  border-color: var(--danger-border);
}

/* Rail (Collapsed Desktop) Mode */
.sidebar.collapsed .nav-item,
.sidebar.collapsed .logout-btn {
  justify-content: center;
  padding: 10px 0;
}

.sidebar.collapsed .user-profile-widget {
  justify-content: center;
  padding: 6px 0;
  background: transparent;
  border-color: transparent;
}

.sidebar.collapsed .rail-bell :deep(.bell-button) {
  justify-content: center;
  padding: 10px 0;
}

.sidebar.collapsed .nav-label,
.sidebar.collapsed .rail-bell :deep(.bell-label),
.sidebar.collapsed .user-info,
.sidebar.collapsed .chev-icon,
.sidebar.collapsed .active-pip {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}

/* Mobile Bar & Responsive Overrides */
.mobilebar {
  display: none;
}

.backdrop {
  position: fixed;
  inset: 0;
  z-index: var(--z-sidebar-backdrop);
  background: var(--scrim);
}

.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.2s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}

@media (max-width: 900px) {
  .sidebar,
  .sidebar.collapsed {
    width: var(--sidebar-width);
    padding: var(--space-md) var(--space-sm);
    transform: translateX(-100%);
  }

  /* The drawer only floats while it is open */
  .sidebar.mobile-open {
    transform: translateX(0);
    box-shadow: var(--shadow-overlay);
  }

  .sidebar.collapsed .sidebar-head {
    flex-direction: row;
    padding: 0 4px var(--space-sm);
  }

  .sidebar.collapsed .nav-item,
  .sidebar.collapsed .logout-btn {
    justify-content: flex-start;
    padding: 9px 12px;
  }

  .sidebar.collapsed .user-profile-widget {
    justify-content: flex-start;
    padding: 8px;
    background: var(--hover-subtle);
    border-color: var(--border-color);
  }

  .sidebar.collapsed .rail-bell :deep(.bell-button) {
    justify-content: flex-start;
    padding: 9px 12px;
  }

  .sidebar.collapsed .nav-label,
  .sidebar.collapsed .rail-bell :deep(.bell-label),
  .sidebar.collapsed .user-info,
  .sidebar.collapsed .chev-icon,
  .sidebar.collapsed .active-pip {
    position: static;
    width: auto;
    height: auto;
    clip-path: none;
  }

  .collapse-toggle {
    display: none;
  }

  .close-toggle {
    display: inline-flex;
  }

  .mobilebar {
    position: sticky;
    top: 0;
    z-index: 10;
    display: flex;
    align-items: center;
    justify-content: space-between;
    height: var(--nav-height);
    padding: 0 var(--space-md);
    background: var(--surface-color);
    border-bottom: 1px solid var(--border-color);
  }

  .mobilebar-brand img {
    height: 28px;
    width: auto;
  }

}

@media (prefers-reduced-motion: reduce) {
  .sidebar,
  .chevron,
  .nav-item,
  .user-profile-widget {
    transition: none !important;
  }
}
</style>
