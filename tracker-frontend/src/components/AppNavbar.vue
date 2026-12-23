<template>
  <header class="app-header">
    <nav class="app-nav" aria-label="Public Navigation">
      <!-- Brand Identity -->
      <RouterLink to="/" class="brand-link" aria-label="Budgies home">
        <div class="brand-lockup">
          <img src="../assets/icons/logo-budgies.svg" alt="Budgies" class="brand-logo" />
          <span class="brand-badge">Fintech</span>
        </div>
      </RouterLink>

      <!-- Center Nav Links -->
      <div class="nav-center">
        <RouterLink to="/" class="nav-link">Home</RouterLink>
        <RouterLink to="/about" class="nav-link">About Project</RouterLink>
        <template v-if="auth.loggedIn">
          <RouterLink to="/dashboard" class="nav-link workspace-link">
            <span>Workspace</span>
            <span class="active-dot"></span>
          </RouterLink>
        </template>
      </div>

      <!-- Right Action Cluster -->
      <div class="nav-actions">
        <!-- Guest State: High-Converting Auth Buttons -->
        <template v-if="!auth.loggedIn">
          <RouterLink to="/login" class="btn-ghost">
            Sign In
          </RouterLink>

          <RouterLink to="/register" class="btn-primary nav-cta">
            <span>Get Started</span>
            <svg class="cta-arrow" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M3 8h10M9 4l4 4-4 4" />
            </svg>
          </RouterLink>
        </template>

        <!-- Authenticated State: Fast App Return & User Pill -->
        <template v-else>
          <RouterLink to="/dashboard" class="btn-primary app-return-btn">
            <span>Open Dashboard</span>
            <svg class="cta-arrow" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M3 8h10M9 4l4 4-4 4" />
            </svg>
          </RouterLink>

          <div class="user-anchor">
            <RouterLink to="/profile" class="user-chip" title="Profile settings">
              <span class="avatar-bubble">{{ initials }}</span>
              <span class="user-short-name">{{ auth.user?.name || 'Account' }}</span>
            </RouterLink>

            <button type="button" class="btn-icon-logout" title="Sign out" @click="handleLogout">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
                <polyline points="16 17 21 12 16 7" />
                <line x1="21" y1="12" x2="9" y2="12" />
              </svg>
            </button>
          </div>
        </template>
      </div>
    </nav>
  </header>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()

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

async function handleLogout() {
  await auth.logout()
  router.push('/login')
}
</script>

<style scoped>
/*
   Navigation Bar Chassis
    */
.app-header {
  position: sticky;
  top: 0;
  z-index: 40;
  background: var(--surface-translucent);
  backdrop-filter: blur(18px);
  -webkit-backdrop-filter: blur(18px);
  border-bottom: 1px solid var(--border-color);
  box-shadow: 0 4px 20px rgba(20, 33, 61, 0.04);
  transition: background-color var(--transition-fast), border-color var(--transition-fast);
}

.app-nav {
  max-width: var(--content-max-width);
  margin: 0 auto;
  height: var(--nav-height);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 var(--space-xl);
  gap: var(--space-md);
}

/*
   Brand Signature
   */
.brand-link {
  display: inline-flex;
  align-items: center;
  text-decoration: none;
  transition: transform var(--transition-fast);
}

.brand-link:hover {
  transform: translateY(-1px);
}

.brand-lockup {
  display: flex;
  align-items: center;
  gap: 10px;
}

.brand-logo {
  height: 32px;
  width: auto;
  display: block;
}

.brand-badge {
  font-size: 0.65rem;
  font-weight: 800;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  padding: 2px 7px;
  border-radius: 999px;
  background: var(--glow-primary);
  color: var(--primary);
  border: 1px solid rgba(252, 163, 17, 0.35);
}

/*
   Center Links
  */
.nav-center {
  display: flex;
  align-items: center;
  gap: 6px;
  background: var(--hover-subtle);
  border: 1px solid var(--border-color);
  padding: 4px 6px;
  border-radius: 999px;
}

.nav-link {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--text-muted);
  font-weight: 600;
  font-size: 0.88rem;
  text-decoration: none;
  padding: 6px 14px;
  border-radius: 999px;
  transition: all var(--transition-fast);
}

.nav-link:hover {
  color: var(--text-main);
  background: rgba(255, 255, 255, 0.6);
}

.nav-link.router-link-exact-active {
  color: var(--brand-navy);
  font-weight: 700;
  background: var(--surface-color);
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.08);
}

.workspace-link {
  color: var(--accent);
}

.active-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--primary);
  box-shadow: 0 0 6px var(--primary);
}

/*
   Right Actions
    */
.nav-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.btn-ghost {
  display: inline-flex;
  align-items: center;
  padding: 8px 16px;
  border-radius: var(--radius-md);
  font-size: 0.88rem;
  font-weight: 700;
  color: var(--accent);
  text-decoration: none;
  transition: all var(--transition-fast);
}

.btn-ghost:hover {
  background: var(--hover-subtle);
  color: var(--brand-black);
}

.nav-cta,
.app-return-btn {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 8px 16px;
  font-size: 0.88rem;
  box-shadow: var(--shadow-primary);
  text-decoration: none;
  border-radius: 999px;
  transition: transform var(--transition-fast), box-shadow var(--transition-fast), background-color var(--transition-fast);
}

.nav-cta:hover,
.app-return-btn:hover {
  transform: translateY(-1px);
  box-shadow: var(--shadow-primary-strong);
}

.cta-arrow {
  width: 14px;
  height: 14px;
  transition: transform var(--transition-fast);
}

.nav-cta:hover .cta-arrow,
.app-return-btn:hover .cta-arrow {
  transform: translateX(2px);
}

/*
   User Profile Anchor (Logged In Public State)
   */
.user-anchor {
  display: flex;
  align-items: center;
  gap: 6px;
  padding-left: 6px;
  border-left: 1px solid var(--border-color);
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px 4px 4px;
  border-radius: 999px;
  background: var(--hover-subtle);
  border: 1px solid var(--border-color);
  text-decoration: none;
  color: var(--text-main);
  transition: all var(--transition-fast);
}

.user-chip:hover {
  background: var(--surface-color);
  border-color: var(--border-strong);
  box-shadow: var(--shadow-card);
}

.avatar-bubble {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: var(--accent);
  color: var(--text-inverse);
  font-size: 0.72rem;
  font-weight: 800;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.user-short-name {
  font-size: 0.82rem;
  font-weight: 700;
  max-width: 100px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.btn-icon-logout {
  width: 34px;
  height: 34px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: transparent;
  border: 1px solid transparent;
  border-radius: 50%;
  color: var(--text-muted);
  cursor: pointer;
  padding: 0;
  transition: all var(--transition-fast);
}

.btn-icon-logout svg {
  width: 17px;
  height: 17px;
}

.btn-icon-logout:hover {
  background: var(--danger-surface);
  border-color: var(--danger-border);
  color: var(--danger);
}

/*
   Responsive Adaptations*/
@media (max-width: 768px) {
  .app-nav {
    padding: 0 var(--space-md);
  }

  .nav-center {
    display: none;
  }

  .user-short-name {
    display: none;
  }

  .user-chip {
    padding: 3px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .brand-link,
  .nav-cta,
  .app-return-btn,
  .cta-arrow {
    transition: none !important;
    transform: none !important;
  }
}
</style>