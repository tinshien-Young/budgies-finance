<template>
  <main class="settings-page">
    <div class="settings-container">
      <header class="settings-header">
        <h1>Profile</h1>
        <p>Manage your personal information and password.</p>
      </header>

      <div class="settings-panel">
        <!-- Personal information -->
        <form class="settings-section" @submit.prevent="saveProfile">
          <div class="section-intro">
            <h2>Personal information</h2>
            <p>This is how your name and email appear across Budgies.</p>
          </div>

          <div class="section-fields">
            <div class="field">
              <label for="name">Full name</label>
              <input
                  id="name"
                  v-model="profileForm.name"
                  type="text"
                  autocomplete="name"
                  :maxlength="255"
                  required
              />
            </div>

            <div class="field">
              <label for="email">Email address</label>
              <input
                  id="email"
                  v-model="profileForm.email"
                  type="email"
                  autocomplete="email"
                  :maxlength="255"
                  required
              />
              <p class="field-hint">Used to sign in. Must not be in use by another account.</p>
            </div>

            <p v-if="profileError" class="form-alert error">{{ profileError }}</p>
            <p v-if="profileSuccess" class="form-alert success">{{ profileSuccess }}</p>

            <div class="section-actions">
              <button type="submit" class="btn-primary btn-lg" :disabled="profileSaving || !profileDirty">
                {{ profileSaving ? 'Saving…' : 'Save changes' }}
              </button>
            </div>
          </div>
        </form>

        <!-- Password -->
        <form class="settings-section" @submit.prevent="savePassword">
          <div class="section-intro">
            <h2>Password</h2>
            <p>Choose a strong password you do not use anywhere else.</p>
          </div>

          <div class="section-fields">
            <div class="field">
              <label for="currentPassword">Current password</label>
              <input
                  id="currentPassword"
                  v-model="passwordForm.currentPassword"
                  type="password"
                  autocomplete="current-password"
                  required
              />
            </div>

            <div class="field">
              <label for="newPassword">New password</label>
              <input
                  id="newPassword"
                  v-model="passwordForm.newPassword"
                  type="password"
                  autocomplete="new-password"
                  :minlength="PASSWORD_MIN_LENGTH"
                  :maxlength="PASSWORD_MAX_LENGTH"
                  required
              />
              <p class="field-hint">
                {{ PASSWORD_MIN_LENGTH }}–{{ PASSWORD_MAX_LENGTH }} characters, using at least
                {{ REQUIRED_CHARACTER_CLASSES }} of: uppercase, lowercase, digit, special character.
              </p>
            </div>

            <div class="field">
              <label for="confirmPassword">Confirm new password</label>
              <input
                  id="confirmPassword"
                  v-model="passwordForm.confirmPassword"
                  type="password"
                  autocomplete="new-password"
                  required
              />
            </div>

            <p v-if="passwordError" class="form-alert error">{{ passwordError }}</p>
            <p v-if="passwordSuccess" class="form-alert success">{{ passwordSuccess }}</p>

            <div class="section-actions">
              <button
                  type="submit"
                  class="btn-primary btn-lg"
                  :disabled="passwordSaving || !passwordComplete"
              >
                {{ passwordSaving ? 'Updating…' : 'Update password' }}
              </button>
            </div>
          </div>
        </form>
      </div>
    </div>
  </main>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch, watchEffect } from 'vue'
import { useAuthStore } from '../stores/auth'
import {
  PASSWORD_MAX_LENGTH,
  PASSWORD_MIN_LENGTH,
  REQUIRED_CHARACTER_CLASSES,
  validateNewPassword,
  validateProfile,
} from '../lib/validation'

const auth = useAuthStore()

// ---- Personal information ----
const profileForm = reactive({ name: '', email: '' })
const profileSaving = ref(false)
const profileError = ref('')
const profileSuccess = ref('')

// Seed from the current user, and re-seed after a successful save.
watchEffect(() => {
  if (auth.user) {
    profileForm.name = auth.user.name
    profileForm.email = auth.user.email
  }
})

const profileDirty = computed(
    () => !!auth.user && (profileForm.name !== auth.user.name || profileForm.email !== auth.user.email),
)

// Drop the confirmation as soon as the user starts editing again.
watch(profileDirty, (dirty) => {
  if (dirty) {
    profileSuccess.value = ''
  }
})

async function saveProfile() {
  profileError.value = ''
  profileSuccess.value = ''

  const validationError = validateProfile(profileForm.name, profileForm.email)
  if (validationError) {
    profileError.value = validationError
    return
  }

  profileSaving.value = true
  try {
    await auth.updateProfile({ name: profileForm.name.trim(), email: profileForm.email.trim() })
    profileSuccess.value = 'Your profile has been updated.'
  } catch (error) {
    profileError.value = error instanceof Error ? error.message : 'Could not save your changes.'
  } finally {
    profileSaving.value = false
  }
}

// ---- Password ----
const passwordForm = reactive({ currentPassword: '', newPassword: '', confirmPassword: '' })
const passwordSaving = ref(false)
const passwordError = ref('')
const passwordSuccess = ref('')

const passwordComplete = computed(
    () => !!(passwordForm.currentPassword && passwordForm.newPassword && passwordForm.confirmPassword),
)

watch(
    () => passwordForm.currentPassword || passwordForm.newPassword || passwordForm.confirmPassword,
    (touched) => {
      if (touched) {
        passwordSuccess.value = ''
      }
    },
)

async function savePassword() {
  passwordError.value = ''
  passwordSuccess.value = ''

  const policyError = validateNewPassword(passwordForm.newPassword)
  if (policyError) {
    passwordError.value = policyError
    return
  }
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    passwordError.value = 'The new passwords do not match.'
    return
  }
  if (passwordForm.newPassword === passwordForm.currentPassword) {
    passwordError.value = 'Choose a password different from your current one.'
    return
  }

  passwordSaving.value = true
  try {
    await auth.changePassword({
      currentPassword: passwordForm.currentPassword,
      newPassword: passwordForm.newPassword,
    })
    passwordForm.currentPassword = ''
    passwordForm.newPassword = ''
    passwordForm.confirmPassword = ''
    passwordSuccess.value = 'Your password has been updated.'
  } catch (error) {
    passwordError.value = error instanceof Error ? error.message : 'Could not update your password.'
  } finally {
    passwordSaving.value = false
  }
}
</script>

<style scoped>
.settings-page {
  min-height: 100vh;
  min-height: 100dvh;
  padding: var(--space-lg) clamp(var(--space-md), 4vw, var(--space-xl));
  background: var(--bg-color);
  color: var(--text-main);
}

@media (max-width: 900px) {
  .settings-page {
    min-height: calc(100dvh - var(--nav-height));
  }
}

.settings-container {
  max-width: 940px;
}

.settings-header {
  margin-bottom: var(--space-lg);
}

.settings-header h1 {
  color: var(--text-main);
  font-size: var(--text-2xl);
  font-weight: var(--weight-bold);
  letter-spacing: -0.01em;
}

.settings-header p {
  margin-top: 6px;
  color: var(--text-muted);
}

/* ---- panel + hairline-divided sections ---- */
.settings-panel {
  background: var(--surface-color);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-card);
}

.settings-section {
  display: grid;
  grid-template-columns: minmax(0, 260px) minmax(0, 1fr);
  gap: clamp(var(--space-lg), 4vw, 56px);
  padding: var(--space-xl) var(--space-lg);
}

.settings-section + .settings-section {
  border-top: 1px solid var(--border-color);
}

.section-intro h2 {
  color: var(--text-main);
  font-size: var(--text-lg);
  font-weight: var(--weight-bold);
}

.section-intro p {
  margin-top: 6px;
  color: var(--text-muted);
  font-size: var(--text-md);
}

.section-fields {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
  max-width: 420px;
}

.section-actions {
  display: flex;
  justify-content: flex-start;
  margin-top: 4px;
}

/* ---- fields ---- */
.field {
  display: grid;
  gap: 6px;
}

.field label {
  color: var(--text-muted);
  font-size: var(--text-sm);
  font-weight: var(--weight-semibold);
}

.field input {
  width: 100%;
  height: var(--control-h-input);
  padding: 0 12px;
  color: var(--text-main);
  background: var(--surface-color);
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-md);
  outline: none;
  font: inherit;
  font-size: var(--text-md);
  transition:
      border-color var(--transition-fast),
      box-shadow var(--transition-fast);
}

.field input:focus {
  border-color: var(--accent);
  box-shadow: var(--ring-focus);
}

.field-hint {
  color: var(--text-muted);
  font-size: var(--text-base);
}

/* ---- alerts ---- */
.form-alert {
  padding: 10px 12px;
  border-radius: var(--radius-md);
  font-size: var(--text-md);
  font-weight: var(--weight-semibold);
}

.form-alert.error {
  color: var(--danger-strong);
  background: var(--danger-surface);
  border: 1px solid var(--danger-border);
}

.form-alert.success {
  color: var(--success-strong);
  background: var(--success-surface);
  border: 1px solid var(--success-border);
}

/* .btn-primary is a global primitive (assets/global.css). */

/* Stack the description above the fields once the two columns get tight. */
@media (max-width: 780px) {
  .settings-section {
    grid-template-columns: 1fr;
    gap: var(--space-md);
    padding: var(--space-lg) var(--space-md);
  }

  .section-fields {
    max-width: none;
  }

  .btn-primary {
    width: 100%;
  }
}
</style>
