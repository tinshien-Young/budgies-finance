<template>
  <div id="app" class="app-root">
    <!-- Authenticated App Shell -->
    <template v-if="isAppLayout">
      <AppSidebar />

      <div
        class="app-viewport"
        :class="{ 'sidebar-collapsed': ui.sidebarCollapsed }"
      >
        <!-- Dynamic Content Pane -->
        <main class="app-main-pane">
          <RouterView v-slot="{ Component, route: currentRoute }">
            <Transition name="view-fade" mode="out-in">
              <component :is="Component" :key="currentRoute.path" />
            </Transition>
          </RouterView>
        </main>
      </div>
    </template>

    <!-- Public / Marketing Layout -->
    <div v-else class="public-layout">
      <AppNavbar />

      <main class="public-main-pane">
        <RouterView v-slot="{ Component, route: currentRoute }">
          <Transition name="view-fade" mode="out-in">
            <component :is="Component" :key="currentRoute.path" />
          </Transition>
        </RouterView>
      </main>

      <footer class="public-footer">
        <div class="footer-inner">
          <div class="footer-brand-lockup">
            <span class="brand-name">Budgies</span>
            <span class="sep">&bull;</span>
            <span class="meta-label">Personal finance</span>
          </div>

          <p class="copyright">&copy; {{ year }} All rights reserved.</p>

          <nav class="footer-links" aria-label="Footer">
            <RouterLink to="/about" class="footer-link">About</RouterLink>
            <RouterLink to="/" class="footer-link">Home</RouterLink>
          </nav>
        </div>
      </footer>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import AppNavbar from './components/AppNavbar.vue'
import AppSidebar from './components/AppSidebar.vue'
import { useAuthStore } from './stores/auth'
import { useUiStore } from './stores/ui'

const route = useRoute()
const auth = useAuthStore()
const ui = useUiStore()

const isAppLayout = computed(() => route.meta.layout === 'app')
const year = new Date().getFullYear()

onMounted(() => {
  auth.loadCurrentUser()
})
</script>

<style scoped>
.app-root {
  min-height: 100vh;
  min-height: 100dvh;
  background-color: var(--bg-color);
  color: var(--text-main);
  font-family: var(--font-family);
  overflow-x: hidden;
}

.app-viewport {
  min-height: 100vh;
  min-height: 100dvh;
  display: flex;
  flex-direction: column;
  padding-left: var(--sidebar-width);
  transition: padding-left var(--transition-fast) ease;
}

.app-viewport.sidebar-collapsed {
  padding-left: var(--sidebar-width-collapsed);
}

.app-main-pane {
  flex: 1;
}

/* Public Layout Shell & Footer */
.public-layout {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  min-height: 100dvh;
}

.public-main-pane {
  flex: 1;
}

.public-footer {
  border-top: 1px solid var(--border-color);
  background: var(--surface-color);
  padding: var(--space-md) var(--space-xl);
  margin-top: auto;
}

.footer-inner {
  max-width: var(--content-max-width);
  margin: 0 auto;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: var(--space-md);
  font-size: var(--text-base);
  color: var(--text-muted);
}

.footer-brand-lockup {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.brand-name {
  font-weight: var(--weight-bold);
  color: var(--text-main);
}

.sep {
  opacity: 0.4;
}

.footer-links {
  display: flex;
  align-items: center;
  gap: var(--space-md);
}

.footer-link {
  color: var(--text-muted);
  text-decoration: none;
  font-weight: var(--weight-medium);
  transition: color var(--transition-fast);
}

.footer-link:hover {
  color: var(--text-main);
}

/* Subtle Page Transition */
.view-fade-enter-active,
.view-fade-leave-active {
  transition: opacity 0.15s ease;
}

.view-fade-enter-from,
.view-fade-leave-to {
  opacity: 0;
}

@media (max-width: 900px) {
  .app-viewport,
  .app-viewport.sidebar-collapsed {
    padding-left: 0;
  }

  .footer-inner {
    flex-direction: column;
    text-align: center;
  }
}
</style>
