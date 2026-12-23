<template>
  <main class="login-page">
    <section class="login-card">
      <div class="login-header">
        <p class="eyebrow">Welcome back</p>
        <h1>Login to Budgies</h1>
        <p>
          Access your dashboard to manage expenses, budgets, and savings goals.
        </p>
      </div>

      <form class="login-form" @submit.prevent="handleLogin">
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
              placeholder="Enter your password"
              autocomplete="current-password"
              :minlength="PASSWORD_MIN_LENGTH"
              :maxlength="PASSWORD_MAX_LENGTH"
              required
          />
        </div>

        <div class="form-options">
          <label class="remember-me">
            <input v-model="form.rememberMe" type="checkbox" />
            <span>Remember me</span>
          </label>

          <RouterLink to="/forgot-password" class="forgot-link">
            Forgot password?
          </RouterLink>
        </div>

        <p v-if="errorMessage" class="error-message">
          {{ errorMessage }}
        </p>

        <button type="submit" class="submit-button">
          Login
        </button>
      </form>

      <p class="register-prompt">
        Do not have an account?
        <RouterLink to="/register">Register here</RouterLink>
      </p>
    </section>
  </main>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { RouterLink, useRouter} from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { PASSWORD_MAX_LENGTH, PASSWORD_MIN_LENGTH, validateCredentials } from '../lib/validation'

const router = useRouter()
const auth = useAuthStore()

const form = reactive({
  email: '',
  password: '',
  rememberMe: false,
})

const errorMessage = ref('')

async function handleLogin() {
  errorMessage.value = ''

  const validationError = validateCredentials(form.email, form.password)
  if (validationError) {
    errorMessage.value = validationError
    return
  }


  const response = await fetch('/api/auth/login', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    credentials: 'include',
    body: JSON.stringify({
      email: form.email,
      password: form.password,
    }),
  })
  const data = await response.json()
  if (!response.ok) {
    errorMessage.value = data.message || 'Login failed.'
    return
  }
  auth.setUser(data)
  router.push('/dashboard')

}
</script>

<style scoped>
.login-page {
  min-height: calc(100vh - var(--nav-height));
  display: grid;
  place-items: center;
  padding: 56px var(--space-md);
}

.login-card {
  width: min(500px, 100%);
  padding: clamp(28px, 5vw, 48px);
  background: var(--surface-color);
  border: 1px solid var(--border-color);
  border-radius: 28px;
  box-shadow: var(--shadow-card);
}

.login-header {
  margin-bottom: 32px;
  text-align: center;
}

.eyebrow {
  margin-bottom: 10px;
  color: var(--primary);
  font-size: 0.82rem;
  font-weight: 800;
  letter-spacing: 0.12em;
  text-transform: uppercase;
}

.login-header h1 {
  margin-bottom: 12px;
  color: var(--accent);
  font-size: clamp(2rem, 5vw, 3rem);
  font-weight: 900;
  line-height: 1.05;
  letter-spacing: -0.05em;
}

.login-header p {
  color: var(--text-muted);
}

.login-form {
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

.form-options {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  color: var(--text-muted);
  font-size: 0.92rem;
}

.remember-me {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
}

.remember-me input {
  width: 16px;
  height: 16px;
  accent-color: var(--primary);
}

.forgot-link {
  color: var(--accent);
  font-weight: 700;
  text-decoration: none;
}

.forgot-link:hover {
  text-decoration: underline;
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

.register-prompt {
  margin-top: 24px;
  color: var(--text-muted);
  text-align: center;
}

.register-prompt a {
  color: var(--accent);
  font-weight: 800;
  text-decoration: none;
}

.register-prompt a:hover {
  text-decoration: underline;
}

@media (max-width: 520px) {
  .form-options {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
