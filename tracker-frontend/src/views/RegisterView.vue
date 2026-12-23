
<template>
  <main class="register-page">
    <section class="register-card">
      <div class="register-header">
        <p class="eyebrow">Create your account</p>
        <h1>Register for Budgies</h1>
        <p>
          Start tracking your income, expenses, budgets, and savings goals in one place.
        </p>
      </div>

      <form class="register-form" @submit.prevent="handleRegister">
        <div class="form-group">
          <label for="fullName">Full name</label>
          <input
              id="fullName"
              v-model="form.fullName"
              type="text"
              placeholder="Enter your full name"
              autocomplete="name"
              required
          />
        </div>

        <div class="form-group">
          <label for="email">Email address</label>
          <input
              id="email"
              v-model="form.email"
              type="email"
              placeholder="Enter your email"
              autocomplete="email"
              required
          />
        </div>

        <div class="form-group">
          <label for="password">Password</label>
          <input
              id="password"
              v-model="form.password"
              type="password"
              placeholder="Create a password"
              autocomplete="new-password"
              :minlength="PASSWORD_MIN_LENGTH"
              :maxlength="PASSWORD_MAX_LENGTH"
              required
          />
          <p class="field-hint">
            At least {{ PASSWORD_MIN_LENGTH }} characters, using at least
            {{ REQUIRED_CHARACTER_CLASSES }} of: uppercase, lowercase, digit, special character.
          </p>
        </div>

        <div class="form-group">
          <label for="confirmPassword">Confirm password</label>
          <input
              id="confirmPassword"
              v-model="form.confirmPassword"
              type="password"
              placeholder="Confirm your password"
              autocomplete="new-password"
              :minlength="PASSWORD_MIN_LENGTH"
              :maxlength="PASSWORD_MAX_LENGTH"
              required
          />
        </div>

        <p v-if="errorMessage" class="error-message">
          {{ errorMessage }}
        </p>

        <button type="submit" class="submit-button">
          Register
        </button>
      </form>

      <p class="login-prompt">
        Already have an account?
        <RouterLink to="/login">Login here</RouterLink>
      </p>
    </section>
  </main>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import {
  PASSWORD_MAX_LENGTH,
  PASSWORD_MIN_LENGTH,
  REQUIRED_CHARACTER_CLASSES,
  isValidEmail,
  validateNewPassword,
} from '../lib/validation'

const router = useRouter()
const auth = useAuthStore()

const form = reactive({
  fullName: '',
  email: '',
  password: '',
  confirmPassword: '',
})

const errorMessage = ref('')

async function handleRegister() {
  errorMessage.value = ''

  if (!form.fullName || !form.email || !form.password) {
    errorMessage.value = 'Please fill in every field.'
    return
  }

  if (!isValidEmail(form.email)) {
    errorMessage.value = 'Please enter a valid email address.'
    return
  }

  const passwordError = validateNewPassword(form.password)
  if (passwordError) {
    errorMessage.value = passwordError
    return
  }

  if (form.password !== form.confirmPassword) {
    errorMessage.value = 'Passwords do not match.'
    return
  }


  const response = await fetch('/api/auth/register', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    credentials: 'include',
    body: JSON.stringify({
      name: form.fullName,
      email: form.email,
      password: form.password,
    }),
  })

  const data = await response.json()

  if (!response.ok) {
    errorMessage.value = data.message || 'Registration failed.'
    return
  }
  auth.setUser(data)
  router.push('/dashboard')




  // Later, connect this to your backend register API.
}
</script>

<style scoped>
.register-page {
  min-height: calc(100vh - var(--nav-height));
  display: grid;
  place-items: center;
  padding: 56px var(--space-md);
}

.register-card {
  width: min(520px, 100%);
  padding: clamp(28px, 5vw, 48px);
  background: var(--surface-color);
  border: 1px solid var(--border-color);
  border-radius: 28px;
  box-shadow: var(--shadow-card);
}

.register-header {
  text-align: center;
  margin-bottom: 32px;
}

.eyebrow {
  margin-bottom: 10px;
  color: var(--primary);
  font-size: 0.82rem;
  font-weight: 800;
  letter-spacing: 0.12em;
  text-transform: uppercase;
}

.register-header h1 {
  margin-bottom: 12px;
  color: var(--accent);
  font-size: clamp(2rem, 5vw, 3rem);
  font-weight: 900;
  line-height: 1.05;
  letter-spacing: -0.05em;
}

.register-header p {
  color: var(--text-muted);
}

.register-form {
  display: grid;
  gap: 18px;
}

.form-group {
  display: grid;
  gap: 8px;
}

.form-group label {
  color: var(--text-muted);
  font-size: 0.95rem;
  font-weight: 700;
}

.form-group input {
  width: 100%;
  padding: 13px 15px;
  color: var(--text-main);
  background: var(--surface-color);
  border: 1px solid var(--border-color);
  border-radius: 14px;
  outline: none;
  font-size: 1rem;
  transition:
      border-color 0.2s ease,
      box-shadow 0.2s ease;
}

.form-group input:focus {
  border-color: var(--primary);
  box-shadow: var(--ring-focus);
}

.field-hint {
  color: var(--text-muted);
  font-size: 0.85rem;
}

.error-message {
  padding: 12px 14px;
  color: var(--danger);
  background: var(--danger-surface);
  border: 1px solid var(--danger-border);
  border-radius: 14px;
  font-weight: 700;
}

.submit-button {
  width: 100%;
  margin-top: 6px;
  padding: 14px 18px;
  color: var(--primary-contrast);
  background: var(--primary);
  border: none;
  border-radius: 999px;
  box-shadow: var(--shadow-primary);
  cursor: pointer;
  font-weight: 800;
  transition:
      transform 0.2s ease,
      background-color 0.2s ease,
      box-shadow 0.2s ease;
}

.submit-button:hover {
  background: var(--primary-hover);
  transform: translateY(-2px);
  box-shadow: var(--shadow-primary-strong);
}

.login-prompt {
  margin-top: 24px;
  color: var(--text-muted);
  text-align: center;
}

.login-prompt a {
  color: var(--accent);
  font-weight: 800;
  text-decoration: none;
}

.login-prompt a:hover {
  text-decoration: underline;
}
</style>
