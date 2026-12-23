import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useUiStore } from '../ui'

const STORAGE_KEY = 'budgies:sidebar-collapsed'

describe('ui store', () => {
  beforeEach(() => {
    localStorage.clear()
    setActivePinia(createPinia())
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('defaults to expanded when nothing is stored', () => {
    expect(useUiStore().sidebarCollapsed).toBe(false)
  })

  it('restores the collapsed state from storage', () => {
    localStorage.setItem(STORAGE_KEY, '1')
    expect(useUiStore().sidebarCollapsed).toBe(true)
  })

  it('treats any value other than "1" as expanded', () => {
    // Guards the exact serialisation: 'true' is not the stored format.
    localStorage.setItem(STORAGE_KEY, 'true')
    expect(useUiStore().sidebarCollapsed).toBe(false)
  })

  it('persists the collapsed state when toggled', () => {
    const ui = useUiStore()

    ui.toggleSidebarCollapsed()
    expect(ui.sidebarCollapsed).toBe(true)
    expect(localStorage.getItem(STORAGE_KEY)).toBe('1')

    ui.toggleSidebarCollapsed()
    expect(ui.sidebarCollapsed).toBe(false)
    expect(localStorage.getItem(STORAGE_KEY)).toBe('0')
  })

  it('falls back to expanded when reading storage throws', () => {
    // Private browsing can make localStorage access throw outright.
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new Error('storage unavailable')
    })

    expect(useUiStore().sidebarCollapsed).toBe(false)
  })

  it('keeps toggling in memory when writing to storage throws', () => {
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('storage unavailable')
    })

    const ui = useUiStore()
    expect(() => ui.toggleSidebarCollapsed()).not.toThrow()
    expect(ui.sidebarCollapsed).toBe(true)
  })

  it('opens and closes the mobile drawer', () => {
    const ui = useUiStore()
    expect(ui.sidebarMobileOpen).toBe(false)

    ui.openMobileSidebar()
    expect(ui.sidebarMobileOpen).toBe(true)

    ui.closeMobileSidebar()
    expect(ui.sidebarMobileOpen).toBe(false)
  })

  it('tracks the drawer separately from the desktop collapse', () => {
    const ui = useUiStore()
    ui.openMobileSidebar()
    ui.toggleSidebarCollapsed()

    expect(ui.sidebarMobileOpen).toBe(true)
    expect(ui.sidebarCollapsed).toBe(true)
  })
})
