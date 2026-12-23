<template>
  <main class="accounts-page">
    <!-- Header Section with Actions -->
    <header class="page-header stagger-enter" style="--delay: 0ms">
      <div class="header-titles">
        <h1>Account Settings</h1>
        <p class="subtitle">Manage account names, base currencies, and bank statement imports.</p>
      </div>

      <div class="header-actions">
        <button
          type="button"
          class="btn-secondary btn-lg"
          :class="{ active: showBankPanel }"
          :aria-expanded="showBankPanel"
          aria-controls="bank-connection-panel"
          @click="showBankPanel = !showBankPanel"
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M3 21h18M3 10h18M5 10v11M19 10v11M9 10v11M15 10v11M12 2L2 7h20L12 2z"></path>
          </svg>
          <span>{{ showBankPanel ? 'Close Bank' : 'Connect Bank' }}</span>
        </button>

        <button
          type="button"
          class="btn-brand btn-lg"
          @click="showCreateModal = true"
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
            <line x1="12" y1="5" x2="12" y2="19"></line>
            <line x1="5" y1="12" x2="19" y2="12"></line>
          </svg>
          <span>New Account</span>
        </button>

        <button
          type="button"
          class="btn-secondary btn-lg"
          :class="{ active: showImportPanel }"
          :aria-expanded="showImportPanel"
          aria-controls="csv-import-panel"
          @click="showImportPanel = !showImportPanel"
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
            <polyline points="14 2 14 8 20 8"></polyline>
            <line x1="12" y1="18" x2="12" y2="12"></line>
            <line x1="9" y1="15" x2="15" y2="15"></line>
          </svg>
          <span>{{ showImportPanel ? 'Close Import' : 'Import CSV' }}</span>
        </button>

        <button
          type="button"
          class="btn-secondary btn-lg"
          :disabled="isExporting"
          @click="handleExportTransactions"
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
            <polyline points="7 10 12 15 17 10"></polyline>
            <line x1="12" y1="15" x2="12" y2="3"></line>
          </svg>
          <span>{{ isExporting ? 'Exporting...' : 'Export' }}</span>
        </button>
      </div>
    </header>

    <!-- Global Feedback Banner -->
    <Transition name="banner-slide">
      <div
        v-if="transferMessage"
        :class="['transfer-message', transferMessage.type]"
        role="status"
      >
        <div class="alert-content">
          <svg v-if="transferMessage.type === 'success'" class="alert-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
            <polyline points="20 6 9 17 4 12"></polyline>
          </svg>
          <svg v-else class="alert-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
            <circle cx="12" cy="12" r="10"></circle>
            <line x1="12" y1="8" x2="12" y2="12"></line>
            <line x1="12" y1="16" x2="12.01" y2="16"></line>
          </svg>
          <span>{{ transferMessage.text }}</span>
        </div>
        <button
          type="button"
          class="btn-close"
          aria-label="Dismiss message"
          @click="transferMessage = null"
        >
          &times;
        </button>
      </div>
    </Transition>

    <Transition name="panel-expand">
      <section
        v-if="showBankPanel"
        id="bank-connection-panel"
        class="card-surface bank-panel stagger-enter"
        aria-labelledby="bank-connection-heading"
      >
        <header class="bank-panel-heading">
          <div>
            <span class="bank-kicker">Basiq hosted consent</span>
            <h2 id="bank-connection-heading">Connect a bank account</h2>
            <p>Use the Basiq Sandbox consent page, then return here and sync your accounts and transactions.</p>
          </div>
          <span v-if="bankConnection" :class="['bank-status', bankConnection.status]">
            {{ bankStatusLabel(bankConnection.status) }}
          </span>
        </header>

        <div class="bank-panel-grid">
          <div class="bank-connect-copy">
            <p>
              Bank credentials are entered only on Basiq's hosted page. This application does not receive them,
              and the mobile number below is sent for verification without being stored locally.
            </p>

            <dl v-if="bankConnection" class="bank-connection-details">
              <div>
                <dt>Imported accounts</dt>
                <dd>{{ bankConnection.accountCount }}</dd>
              </div>
              <div>
                <dt>Last synced</dt>
                <dd>{{ formatDateTime(bankConnection.lastSyncedAt) }}</dd>
              </div>
            </dl>

            <div v-if="bankConnection" class="bank-actions">
              <button
                type="button"
                class="btn-primary"
                :disabled="isBankSyncing"
                @click="handleSyncBank"
              >
                {{ isBankSyncing ? 'Syncing...' : 'Sync bank data' }}
              </button>
              <button
                type="button"
                class="btn-danger"
                :disabled="isBankDisconnecting"
                @click="handleDisconnectBank"
              >
                {{ isBankDisconnecting ? 'Disconnecting...' : 'Disconnect' }}
              </button>
            </div>
          </div>

          <form class="bank-link-form" @submit.prevent="handleCreateBankLink">
            <div class="form-group">
              <label for="bankMobile">Mobile number for Basiq 2FA</label>
              <input
                id="bankMobile"
                v-model.trim="bankForm.mobile"
                class="input-text"
                type="tel"
                autocomplete="tel"
                inputmode="tel"
                pattern="\+[1-9][0-9]{7,14}"
                placeholder="+61412345678"
                required
              />
              <small class="field-help">Use international E.164 format, including the leading +.</small>
            </div>
            <button type="submit" class="btn-secondary" :disabled="isBankConnecting">
              {{ isBankConnecting ? 'Preparing consent...' : bankConnection ? 'Create a new consent link' : 'Create consent link' }}
            </button>

            <div v-if="bankAuthLink" class="bank-auth-link" role="status">
              <strong>Your secure consent link is ready.</strong>
              <span>It expires {{ formatDateTime(bankAuthLink.expiresAt) }}.</span>
              <a :href="bankAuthLink.url" target="_blank" rel="noopener noreferrer">
                Open Basiq consent
              </a>
              <small>After completing consent, return to this page and choose “Sync bank data”.</small>
            </div>
          </form>
        </div>
      </section>
    </Transition>

    <!-- Balance Summary Banner -->
    <section class="kpi-banner stagger-enter" style="--delay: 60ms">
      <article class="stat-card">
        <span class="stat-label">Total Liquid Balance</span>
        <span class="stat-value">${{ totalBalance.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) }}</span>
        <span class="stat-sub">Across all registered repositories</span>
      </article>

      <article class="stat-card">
        <span class="stat-label">Tracked Accounts</span>
        <div class="stat-row">
          <span class="stat-value">{{ accounts.length }}</span>
        </div>
        <span class="stat-sub">{{ accounts.length === 1 ? '1 ledger account active' : `${accounts.length} ledger accounts active` }}</span>
      </article>

      <article class="stat-card">
        <span class="stat-label">Active Selection</span>
        <span class="stat-value text-truncate">{{ selectedAccount?.name || 'None Selected' }}</span>
        <span class="stat-sub">
          {{ selectedAccount ? `${selectedAccount.currency} $${formatCurrency(selectedAccount.balance)}` : 'Select an account below' }}
        </span>
      </article>
    </section>

    <!-- Expandable CSV Import Studio -->
    <Transition name="panel-expand">
      <section
        v-if="showImportPanel"
        id="csv-import-panel"
        class="card-surface import-panel stagger-enter"
        aria-labelledby="import-heading"
      >
        <header class="import-heading">
          <div class="import-title">
            <div class="import-icon-badge" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                <polyline points="14 2 14 8 20 8"></polyline>
                <line x1="16" y1="13" x2="8" y2="13"></line>
                <line x1="16" y1="17" x2="8" y2="17"></line>
                <polyline points="10 9 9 9 8 9"></polyline>
              </svg>
            </div>
            <div>
              <h2 id="import-heading">Import bank transactions</h2>
              <p>Import Date, Amount, Description, and Balance, with an optional fifth Category column. You can change categories later in Transaction History.</p>
            </div>
          </div>

          <button
            type="button"
            class="btn-close"
            aria-label="Close import panel"
            @click="closeImportPanel"
          >
            &times;
          </button>
        </header>

        <form class="import-form" @submit.prevent="handleImportCsv">
          <div class="import-details-row">
            <div class="form-group name-group">
              <label for="importAccountName">Target Account Name</label>
              <input
                id="importAccountName"
                v-model.trim="importForm.accountName"
                type="text"
                maxlength="100"
                placeholder="e.g. Everyday Checking"
                class="input-text"
                required
              />
            </div>

            <div class="form-group currency-group">
              <label for="importCurrency">Currency</label>
              <select id="importCurrency" v-model="importForm.currency" class="input-select" required>
                <option value="AUD">AUD - Australian Dollar</option>
                <option value="USD">USD - US Dollar</option>
                <option value="EUR">EUR - Euro</option>
                <option value="GBP">GBP - British Pound</option>
                <option value="NZD">NZD - New Zealand Dollar</option>
              </select>
            </div>
          </div>

          <!-- Drag and Drop Zone -->
          <div class="file-upload-group">
            <span class="file-upload-label">Upload Statement File</span>
            <label
              :class="['file-drop-zone', { 'has-file': selectedFile, 'is-dragging': isDragging }]"
              for="csvFile"
              @dragover.prevent="isDragging = true"
              @dragleave.prevent="isDragging = false"
              @drop.prevent="handleDrop"
            >
              <span class="file-upload-icon-box" aria-hidden="true">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                  <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
                  <polyline points="17 8 12 3 7 8"></polyline>
                  <line x1="12" y1="3" x2="12" y2="15"></line>
                </svg>
              </span>
              <div class="file-upload-copy">
                <strong>
                  {{ selectedFile?.name || 'Drop your CSV file here, or browse files' }}
                </strong>
                <span v-if="selectedFile" class="file-meta-tag">
                  {{ formatFileSize(selectedFile.size) }} &bull; Ready to ingest
                </span>
                <span v-else class="file-hint-tag">
                  Comma-separated values (.csv) &bull; Maximum 5 MB
                </span>
              </div>
            </label>
            <input
              id="csvFile"
              ref="fileInput"
              class="visually-hidden"
              type="file"
              accept=".csv,text/csv"
              required
              @change="handleFileChange"
            />
          </div>

          <footer class="import-footer">
            <p class="security-note">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <rect x="3" y="11" width="18" height="11" rx="2" ry="2"></rect>
                <path d="M7 11V7a5 5 0 0 1 10 0v4"></path>
              </svg>
              <span>Transactions will post directly to your ledger.</span>
            </p>
            <div class="import-actions">
              <button
                type="button"
                class="btn-secondary"
                @click="closeImportPanel"
              >
                Cancel
              </button>
              <button
                type="submit"
                class="btn-primary"
                :disabled="isImporting || !selectedFile || !importForm.accountName"
              >
                {{ isImporting ? 'Importing...' : 'Import transactions' }}
              </button>
            </div>
          </footer>
        </form>
      </section>
    </Transition>

    <!-- Content Workspace -->
    <div class="content-grid stagger-enter" style="--delay: 120ms">
      <!-- Left Column: Accounts Directory -->
      <section class="card-surface account-list-panel">
        <header class="account-panel-heading">
          <div>
            <h2>Your Accounts</h2>
            <p class="panel-sub">Select an account to view and edit details</p>
          </div>
          <span class="account-count-badge">{{ accounts.length }} Accounts</span>
        </header>

        <div v-if="loading" class="state-message">
          <div class="spinner"></div>
          <p>Loading accounts from database...</p>
        </div>

        <div v-else-if="accounts.length === 0" class="empty-accounts-view">
          <p>No accounts found in your database.</p>
          <button class="btn-primary btn-sm" @click="showCreateModal = true">+ Create Account</button>
        </div>

        <ul v-else class="account-list" role="listbox" aria-label="Accounts list">
          <li
            v-for="account in accounts"
            :key="account.id"
            :class="['account-item', { active: selectedAccount?.id === account.id }]"
            tabindex="0"
            role="option"
            :aria-selected="selectedAccount?.id === account.id"
            @click="selectAccount(account)"
            @keydown.enter="selectAccount(account)"
            @keydown.space.prevent="selectAccount(account)"
          >
            <div class="account-item-chassis">
              <div class="account-icon-orb" :class="account.type || 'bank'">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                  <path d="M3 21h18M3 10h18M5 10v11M19 10v11M9 10v11M15 10v11M12 2L2 7h20L12 2z"></path>
                </svg>
              </div>

              <div class="account-info">
                <div class="account-name-row">
                  <span class="account-name">{{ account.name }}</span>
                  <span class="account-type-badge">{{ accountTypeLabel(account.type || 'bank') }}</span>
                </div>
                <div class="account-balance-row">
                  <span class="account-balance">{{ account.currency || 'AUD' }} ${{ formatCurrency(account.balance) }}</span>
                  <span v-if="account.institutionName" class="account-institution">&bull; {{ account.institutionName }}</span>
                </div>
              </div>

              <div class="active-indicator" aria-hidden="true"></div>
            </div>
          </li>
        </ul>
      </section>

      <!-- Right Column: Account Editor Panel -->
      <section class="card-surface edit-panel">
        <header class="edit-panel-header">
          <div>
            <h2>{{ selectedAccount ? 'Edit Account' : 'Select an Account' }}</h2>
            <p class="panel-sub">
              {{ selectedAccount ? `Modifying settings for ${selectedAccount.name}` : 'Choose an account from the directory to edit' }}
            </p>
          </div>
          <span v-if="selectedAccount" class="badge-account-id">ID: {{ selectedAccount.id.slice(0, 8) }}...</span>
        </header>

        <form
          v-if="selectedAccount"
          class="edit-form"
          @submit.prevent="saveAccount"
        >
          <div class="form-group">
            <label for="accountName">Account Name</label>
            <input
              id="accountName"
              v-model="editForm.name"
              type="text"
              maxlength="100"
              class="input-text"
              placeholder="e.g. Everyday Checking"
              required
            />
          </div>

          <div class="form-row">
            <div class="form-group">
              <label for="balance">Current Balance (Calculated)</label>
              <div class="input-prefix-wrapper">
                <span class="input-prefix">$</span>
                <input
                  id="balance"
                  :value="formatCurrency(selectedAccount.balance)"
                  type="text"
                  class="input-text prefixed-input disabled-input"
                  disabled
                />
              </div>
              <small class="field-help">
                {{ selectedAccount.type === 'bank'
                  ? 'Bank account balance is supplied by the latest Basiq sync.'
                  : 'Account balance is automatically calculated from ledger transactions.' }}
              </small>
            </div>

            <div class="form-group">
              <label for="currency">Base Currency</label>
              <select
                id="currency"
                v-model="editForm.currency"
                :class="['input-select', { 'disabled-input': selectedAccount.type === 'bank' }]"
                :disabled="selectedAccount.type === 'bank'"
                required
              >
                <option value="AUD">AUD - Australian Dollar</option>
                <option value="USD">USD - US Dollar</option>
                <option value="EUR">EUR - Euro</option>
                <option value="GBP">GBP - British Pound</option>
                <option value="NZD">NZD - New Zealand Dollar</option>
              </select>
            </div>
          </div>

          <!-- Status Messages -->
          <div v-if="errorMessage" class="form-feedback error-message" role="alert">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <circle cx="12" cy="12" r="10"></circle>
              <line x1="12" y1="8" x2="12" y2="12"></line>
              <line x1="12" y1="16" x2="12.01" y2="16"></line>
            </svg>
            <span>{{ errorMessage }}</span>
          </div>

          <div v-if="successMessage" class="form-feedback success-message" role="status">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
              <polyline points="20 6 9 17 4 12"></polyline>
            </svg>
            <span>{{ successMessage }}</span>
          </div>

          <div class="form-actions">
            <button
              v-if="selectedAccount.type !== 'bank'"
              type="button"
              class="btn-danger"
              :disabled="isSaving"
              @click="handleDeleteAccount"
            >
              Delete Account
            </button>
            <button
              v-else
              type="button"
              class="btn-secondary"
              @click="showBankPanel = true"
            >
              Manage bank connection
            </button>
            <button
              type="submit"
              class="btn-primary btn-lg"
              :disabled="isSaving"
            >
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
                <polyline points="20 6 9 17 4 12"></polyline>
              </svg>
              <span>{{ isSaving ? 'Saving...' : 'Save changes' }}</span>
            </button>
          </div>
        </form>

        <div v-else class="empty-state">
          <div class="empty-icon-box">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
              <rect x="2" y="7" width="20" height="14" rx="2" ry="2"></rect>
              <path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"></path>
            </svg>
          </div>
          <h3>Select an account to edit</h3>
          <p>Please select an account from the list or create one to manage its settings.</p>
        </div>
      </section>
    </div>

    <!-- Create Account Modal Dialog -->
    <Teleport to="body">
      <Transition name="modal-fade">
        <div v-if="showCreateModal" class="modal-backdrop" @click.self="showCreateModal = false">
          <div class="modal-card card-surface">
            <div class="modal-header">
              <h3>Create New Account</h3>
              <button class="btn-close" @click="showCreateModal = false">&times;</button>
            </div>

            <form class="create-form" @submit.prevent="handleCreateAccount">
              <div class="form-group">
                <label for="newAccountName">Account Name</label>
                <input
                  id="newAccountName"
                  v-model.trim="newAccount.name"
                  type="text"
                  maxlength="100"
                  placeholder="e.g. Everyday Checking"
                  class="input-text"
                  required
                />
              </div>

              <div class="form-group">
                <label for="newCurrency">Base Currency</label>
                <select id="newCurrency" v-model="newAccount.currency" class="input-select" required>
                  <option value="AUD">AUD - Australian Dollar</option>
                  <option value="USD">USD - US Dollar</option>
                  <option value="EUR">EUR - Euro</option>
                  <option value="GBP">GBP - British Pound</option>
                  <option value="NZD">NZD - New Zealand Dollar</option>
                </select>
              </div>

              <div class="modal-footer">
                <button type="button" class="btn-secondary" @click="showCreateModal = false">Cancel</button>
                <button type="submit" class="btn-primary" :disabled="isCreating">
                  {{ isCreating ? 'Creating...' : 'Create Account' }}
                </button>
              </div>
            </form>
          </div>
        </div>
      </Transition>
    </Teleport>
  </main>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  getAccounts,
  createAccount,
  updateAccount,
  deleteAccount,
  importCsvStatement,
  exportCsvTransactions,
  type Account
} from '../services/accountService'
import {
  createBankAuthLink,
  disconnectBank,
  getBankConnections,
  syncBankConnection,
  type BankAuthLink,
  type BankConnection,
} from '../services/bankConnectionService'

interface TransferMessage {
  type: 'success' | 'error'
  text: string
}

const accounts = ref<Account[]>([])
const selectedAccount = ref<Account | null>(null)
const loading = ref(true)
const isSaving = ref(false)
const isCreating = ref(false)
const isImporting = ref(false)
const isExporting = ref(false)
const isBankConnecting = ref(false)
const isBankSyncing = ref(false)
const isBankDisconnecting = ref(false)
const showImportPanel = ref(false)
const showBankPanel = ref(false)
const showCreateModal = ref(false)
const isDragging = ref(false)
const selectedFile = ref<File | null>(null)
const fileInput = ref<HTMLInputElement | null>(null)
const errorMessage = ref('')
const successMessage = ref('')
const transferMessage = ref<TransferMessage | null>(null)
const bankConnections = ref<BankConnection[]>([])
const bankAuthLink = ref<BankAuthLink | null>(null)

const editForm = ref({
  name: '',
  currency: 'AUD',
})

const newAccount = reactive({
  name: '',
  currency: 'AUD',
})

const importForm = reactive({
  accountName: '',
  currency: 'AUD',
})

const bankForm = reactive({
  mobile: '',
})

const bankConnection = computed(() => bankConnections.value[0] ?? null)

const totalBalance = computed(() => {
  return accounts.value.reduce((acc, a) => acc + (Number(a.balance) || 0), 0)
})

async function fetchAccounts(preferredAccountId?: string) {
  loading.value = true
  errorMessage.value = ''

  try {
    const list = await getAccounts()
    accounts.value = list

    if (list.length > 0) {
      const accountId = preferredAccountId || selectedAccount.value?.id
      const accountToSelect =
        accounts.value.find((acc) => acc.id === accountId) ?? list[0]
      if (accountToSelect) selectAccount(accountToSelect)
    } else {
      selectedAccount.value = null
    }
  } catch (err: any) {
    errorMessage.value = err.message || 'Unable to retrieve accounts from backend.'
    accounts.value = []
    selectedAccount.value = null
  } finally {
    loading.value = false
  }
}

async function fetchBankConnections() {
  bankConnections.value = await getBankConnections()
}

async function handleCreateBankLink() {
  if (!bankForm.mobile) return
  isBankConnecting.value = true
  transferMessage.value = null
  try {
    bankAuthLink.value = await createBankAuthLink(bankForm.mobile)
    bankForm.mobile = ''
    await fetchBankConnections()
    transferMessage.value = {
      type: 'success',
      text: 'Secure Basiq consent link created. Open it to connect the sandbox bank.',
    }
  } catch (error: any) {
    transferMessage.value = {
      type: 'error',
      text: error.message || 'Failed to create the bank consent link.',
    }
  } finally {
    isBankConnecting.value = false
  }
}

async function handleSyncBank() {
  if (!bankConnection.value) return
  isBankSyncing.value = true
  transferMessage.value = null
  try {
    const result = await syncBankConnection(bankConnection.value.id)
    await Promise.all([fetchBankConnections(), fetchAccounts()])
    const imported = result.createdTransactions
    const updated = result.updatedTransactions
    transferMessage.value = {
      type: 'success',
      text: result.status === 'connected'
        ? `Bank sync complete: ${imported} new and ${updated} updated transactions.`
        : 'No active bank connection was found yet. Complete Basiq consent, wait for processing, then sync again.',
    }
  } catch (error: any) {
    transferMessage.value = {
      type: 'error',
      text: error.message || 'Failed to sync bank data.',
    }
  } finally {
    isBankSyncing.value = false
  }
}

async function handleDisconnectBank() {
  if (!bankConnection.value) return
  if (!confirm('Disconnect Basiq and remove all locally imported bank accounts and transactions?')) return
  isBankDisconnecting.value = true
  transferMessage.value = null
  try {
    await disconnectBank(bankConnection.value.id)
    bankConnections.value = []
    bankAuthLink.value = null
    await fetchAccounts()
    transferMessage.value = {
      type: 'success',
      text: 'Bank connection and imported bank data were removed.',
    }
  } catch (error: any) {
    transferMessage.value = {
      type: 'error',
      text: error.message || 'Failed to disconnect the bank.',
    }
  } finally {
    isBankDisconnecting.value = false
  }
}

function selectAccount(account: Account) {
  selectedAccount.value = account
  editForm.value = {
    name: account.name,
    currency: account.currency || 'AUD',
  }
  successMessage.value = ''
  errorMessage.value = ''
}

async function handleCreateAccount() {
  if (!newAccount.name.trim()) return

  isCreating.value = true
  errorMessage.value = ''

  try {
    const created = await createAccount({
      name: newAccount.name.trim(),
      currency: newAccount.currency,
    })

    accounts.value.push(created)
    selectAccount(created)
    showCreateModal.value = false

    newAccount.name = ''
    newAccount.currency = 'AUD'

    transferMessage.value = {
      type: 'success',
      text: `Account "${created.name}" created successfully.`,
    }
  } catch (err: any) {
    transferMessage.value = {
      type: 'error',
      text: err.message || 'Failed to create account.',
    }
  } finally {
    isCreating.value = false
  }
}

async function saveAccount() {
  if (!selectedAccount.value) return

  isSaving.value = true
  errorMessage.value = ''
  successMessage.value = ''

  try {
    const updated = await updateAccount(selectedAccount.value.id, {
      name: editForm.value.name.trim(),
      currency: selectedAccount.value.type === 'bank' ? undefined : editForm.value.currency,
    })

    const index = accounts.value.findIndex(
      (account) => account.id === selectedAccount.value?.id
    )

    if (index !== -1) {
      accounts.value[index] = updated
      selectedAccount.value = updated
    }

    successMessage.value = 'Account updated successfully!'
  } catch (error: any) {
    errorMessage.value = error.message || 'Failed to save changes.'
  } finally {
    isSaving.value = false
  }
}

async function handleDeleteAccount() {
  if (!selectedAccount.value) return
  if (!confirm(`Permanently delete account "${selectedAccount.value.name}"?`)) return

  isSaving.value = true
  try {
    await deleteAccount(selectedAccount.value.id)
    accounts.value = accounts.value.filter(a => a.id !== selectedAccount.value?.id)
    selectedAccount.value = accounts.value[0] || null
    if (selectedAccount.value) {
      selectAccount(selectedAccount.value)
    }
    transferMessage.value = {
      type: 'success',
      text: 'Account deleted successfully.',
    }
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to delete account.'
  } finally {
    isSaving.value = false
  }
}

function handleFileChange(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  validateAndSetFile(file)
}

function handleDrop(event: DragEvent) {
  isDragging.value = false
  const file = event.dataTransfer?.files?.[0]
  validateAndSetFile(file)
}

function validateAndSetFile(file?: File) {
  transferMessage.value = null

  if (!file) {
    selectedFile.value = null
    return
  }

  if (!file.name.toLowerCase().endsWith('.csv')) {
    selectedFile.value = null
    transferMessage.value = {
      type: 'error',
      text: 'Please choose a CSV file.',
    }
    resetFileInput()
    return
  }

  if (file.size > 5 * 1024 * 1024) {
    selectedFile.value = null
    transferMessage.value = {
      type: 'error',
      text: 'CSV files must be 5 MB or smaller.',
    }
    resetFileInput()
    return
  }

  selectedFile.value = file
}

async function handleImportCsv() {
  if (!selectedFile.value || !importForm.accountName.trim()) return

  isImporting.value = true
  transferMessage.value = null

  try {
    const result = await importCsvStatement(
      selectedFile.value,
      importForm.accountName,
      importForm.currency
    )

    const noun = result.importedCount === 1 ? 'transaction' : 'transactions'
    transferMessage.value = {
      type: 'success',
      text: `${result.importedCount} ${noun} imported into ${result.accountName}.`,
    }

    closeImportPanel()
    await fetchAccounts(result.accountId)
  } catch (error: any) {
    transferMessage.value = {
      type: 'error',
      text: error.message || 'Failed to import the CSV.',
    }
  } finally {
    isImporting.value = false
  }
}

async function handleExportTransactions() {
  isExporting.value = true
  transferMessage.value = null

  try {
    const { blob, filename } = await exportCsvTransactions()
    const downloadUrl = URL.createObjectURL(blob)
    const link = document.createElement('a')

    link.href = downloadUrl
    link.download = filename
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(downloadUrl)

    transferMessage.value = {
      type: 'success',
      text: 'Your transaction export has downloaded.',
    }
  } catch (error: any) {
    transferMessage.value = {
      type: 'error',
      text: error.message || 'Failed to export transactions.',
    }
  } finally {
    isExporting.value = false
  }
}

function closeImportPanel() {
  showImportPanel.value = false
  importForm.accountName = ''
  importForm.currency = 'AUD'
  selectedFile.value = null
  resetFileInput()
}

function resetFileInput() {
  if (fileInput.value) {
    fileInput.value.value = ''
  }
}

function accountTypeLabel(type: string) {
  const labels: Record<string, string> = {
    bank: 'Bank',
    csv_import: 'CSV Import',
    manual: 'Manual',
  }
  return labels[type] || 'Account'
}

function bankStatusLabel(status: BankConnection['status']) {
  const labels: Record<BankConnection['status'], string> = {
    'awaiting-consent': 'Awaiting consent',
    connected: 'Connected',
    error: 'Needs attention',
  }
  return labels[status]
}

function formatDateTime(value: string | null) {
  if (!value) return 'Not synced yet'
  return new Intl.DateTimeFormat('en-AU', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(new Date(value))
}

function formatCurrency(value: number) {
  return Number(value).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

function formatFileSize(bytes: number) {
  if (bytes < 1024 * 1024) {
    return `${Math.max(1, Math.round(bytes / 1024))} KB`
  }
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
}

onMounted(() => {
  void Promise.all([fetchAccounts(), fetchBankConnections()])
})
</script>

<style scoped>
/* Page Scaffolding & Layout */
.accounts-page {
  width: 100%;
  max-width: var(--content-max-width);
  margin: 0 auto;
  padding: var(--space-lg) clamp(var(--space-md), 3vw, var(--space-xl));
}

.stagger-enter {
  animation: glideUp 0.45s cubic-bezier(0.16, 1, 0.3, 1) both;
  animation-delay: var(--delay, 0ms);
}

@keyframes glideUp {
  from {
    opacity: 0;
    transform: translateY(14px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* Header Area */
.page-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-md);
  margin-bottom: var(--space-lg);
  flex-wrap: wrap;
}

.page-header h1 {
  font-size: var(--text-2xl);
  font-weight: var(--weight-bold);
  color: var(--text-main);
  letter-spacing: -0.01em;
  line-height: 1.15;
}

.subtitle {
  color: var(--text-muted);
  font-size: var(--text-md);
  margin-top: 4px;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.btn-lg.active {
  background: var(--selected-surface);
  border-color: var(--border-strong);
  color: var(--text-main);
}

/* KPI Banner */
.kpi-banner {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: var(--space-md);
  margin-bottom: var(--space-lg);
}

.stat-card {
  background: var(--surface-color);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  padding: var(--space-md);
  box-shadow: var(--shadow-card);
  display: flex;
  flex-direction: column;
  gap: 4px;
  transition: transform var(--transition-fast), border-color var(--transition-fast);
}

.stat-card:hover {
  transform: translateY(-2px);
  border-color: var(--border-strong);
}

.stat-label {
  font-size: var(--text-sm);
  font-weight: var(--weight-bold);
  color: var(--text-muted);
}

.stat-value {
  font-size: var(--text-2xl);
  font-weight: var(--weight-bold);
  color: var(--brand-navy);
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
}

.stat-sub {
  font-size: var(--text-sm);
  color: var(--text-muted);
}

.text-truncate {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.stat-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

/* Feedback Banner */
.transfer-message {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-sm);
  margin-bottom: var(--space-md);
  padding: var(--space-sm) var(--space-md);
  border-radius: var(--radius-md);
  font-size: var(--text-md);
  border: 1px solid;
}

.alert-content {
  display: flex;
  align-items: center;
  gap: 10px;
}

.alert-icon {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
}

.transfer-message.success {
  background-color: var(--success-surface);
  border-color: var(--success-border);
  color: var(--success-strong);
}

.transfer-message.error {
  background-color: var(--danger-surface);
  border-color: var(--danger-border);
  color: var(--danger-strong);
}


.banner-slide-enter-active,
.banner-slide-leave-active {
  transition: opacity 0.25s ease, transform 0.25s ease;
}

.banner-slide-enter-from,
.banner-slide-leave-to {
  opacity: 0;
  transform: translateY(-8px);
}

/* Hosted Bank Connection */
.bank-panel {
  margin-bottom: var(--space-lg);
  padding: 0;
  overflow: hidden;
  border-top: 4px solid var(--brand-navy);
}

.bank-panel-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-md);
  padding: var(--space-md) var(--space-lg);
  border-bottom: 1px solid var(--border-color);
}

.bank-panel-heading h2 {
  margin-top: 2px;
  color: var(--brand-navy);
  font-size: var(--text-xl);
  font-weight: var(--weight-bold);
}

.bank-panel-heading p,
.bank-connect-copy > p {
  color: var(--text-muted);
  font-size: var(--text-base);
  line-height: 1.55;
}

.bank-kicker {
  color: var(--primary);
  font-size: var(--text-sm);
  font-weight: var(--weight-bold);
}

.bank-status {
  flex-shrink: 0;
  padding: 4px 9px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-full);
  background: var(--hover-subtle);
  color: var(--text-muted);
  font-size: var(--text-sm);
  font-weight: var(--weight-bold);
}

.bank-status.connected {
  border-color: var(--success-border);
  background: var(--success-surface);
  color: var(--success-strong);
}

.bank-status.error {
  border-color: var(--danger-border);
  background: var(--danger-surface);
  color: var(--danger-strong);
}

.bank-panel-grid {
  display: grid;
  grid-template-columns: 1.2fr 1fr;
  gap: var(--space-lg);
  padding: var(--space-lg);
}

.bank-connect-copy,
.bank-link-form {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
}

.bank-connection-details {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-sm);
  margin: 0;
}

.bank-connection-details div {
  padding: 10px 12px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  background: var(--hover-subtle);
}

.bank-connection-details dt {
  color: var(--text-muted);
  font-size: var(--text-sm);
  font-weight: var(--weight-bold);
}

.bank-connection-details dd {
  margin: 3px 0 0;
  color: var(--brand-navy);
  font-size: var(--text-md);
  font-weight: var(--weight-bold);
}

.bank-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.bank-link-form {
  padding: var(--space-md);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  background: var(--hover-subtle);
}

.bank-auth-link {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px;
  border: 1px solid var(--success-border);
  border-radius: var(--radius-md);
  background: var(--success-surface);
  color: var(--text-main);
  font-size: var(--text-base);
}

.bank-auth-link a {
  align-self: flex-start;
  margin-top: 5px;
  color: var(--brand-navy);
  font-weight: var(--weight-bold);
}

.bank-auth-link small {
  color: var(--text-muted);
}

/* Import Panel */
.import-panel {
  margin-bottom: var(--space-lg);
  padding: 0;
  overflow: hidden;
  border-top: 4px solid var(--primary);
}

.import-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--space-md) var(--space-lg);
  border-bottom: 1px solid var(--border-color);
}

.import-title {
  display: flex;
  align-items: center;
  gap: 14px;
}

.import-icon-badge {
  width: 40px;
  height: 40px;
  border-radius: var(--radius-md);
  background: var(--bg-color);
  color: var(--text-muted);
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--border-color);
}

.import-icon-badge svg {
  width: 20px;
  height: 20px;
}

.import-heading h2 {
  font-size: var(--text-xl);
  font-weight: var(--weight-bold);
  color: var(--brand-navy);
}

.import-heading p {
  color: var(--text-muted);
  font-size: var(--text-base);
}

.import-form {
  padding: var(--space-md) var(--space-lg);
}

.import-details-row {
  display: grid;
  grid-template-columns: 2fr 1fr;
  gap: var(--space-md);
}

.file-upload-group {
  margin-top: var(--space-md);
}

.file-upload-label {
  display: block;
  margin-bottom: 6px;
  color: var(--text-muted);
  font-size: var(--text-base);
  font-weight: var(--weight-bold);
}

.file-drop-zone {
  display: flex;
  align-items: center;
  gap: 16px;
  min-height: 110px;
  padding: var(--space-md);
  background: var(--hover-subtle);
  border: 2px dashed var(--border-strong);
  border-radius: var(--radius-md);
  cursor: pointer;
  transition: all var(--transition-fast);
}

.file-drop-zone:hover,
.file-drop-zone.is-dragging {
  background: var(--selected-surface);
  border-color: var(--border-strong);
}

.file-drop-zone.has-file {
  background: var(--success-surface);
  border-color: var(--success-border);
  border-style: solid;
}

.file-upload-icon-box {
  width: 44px;
  height: 44px;
  border-radius: var(--radius-md);
  background: var(--surface-color);
  border: 1px solid var(--border-color);
  color: var(--brand-navy);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.file-upload-icon-box svg {
  width: 20px;
  height: 20px;
}

.file-upload-copy {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.file-upload-copy strong {
  font-size: var(--text-md);
  color: var(--brand-navy);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-meta-tag {
  font-size: var(--text-sm);
  color: var(--success-strong);
  font-weight: var(--weight-semibold);
  margin-top: 2px;
}

.file-hint-tag {
  font-size: var(--text-sm);
  color: var(--text-muted);
  margin-top: 2px;
}

.import-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-md);
  margin-top: var(--space-md);
  padding-top: var(--space-sm);
  border-top: 1px solid var(--border-color);
}

.security-note {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: var(--text-sm);
  color: var(--text-muted);
}

.security-note svg {
  width: 14px;
  height: 14px;
  flex-shrink: 0;
}

.import-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}


.panel-expand-enter-active,
.panel-expand-leave-active {
  transition: all 0.28s cubic-bezier(0.16, 1, 0.3, 1);
}

.panel-expand-enter-from,
.panel-expand-leave-to {
  opacity: 0;
  transform: translateY(-10px);
}

/* Split Grid Workspace */
.content-grid {
  display: grid;
  grid-template-columns: 1fr 1.6fr;
  gap: var(--space-lg);
  align-items: start;
}

/* Left Panel */
.account-list-panel {
  padding: 0;
  overflow: hidden;
}

.account-panel-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: var(--space-md) var(--space-lg);
  border-bottom: 1px solid var(--border-color);
}

.account-panel-heading h2 {
  font-size: var(--text-xl);
  font-weight: var(--weight-bold);
  color: var(--brand-navy);
}

.panel-sub {
  font-size: var(--text-base);
  color: var(--text-muted);
  margin-top: 2px;
}

.account-count-badge {
  font-size: var(--text-sm);
  font-weight: var(--weight-bold);
  background: var(--hover-subtle);
  color: var(--brand-navy);
  padding: 3px 8px;
  border-radius: var(--radius-full);
  border: 1px solid var(--border-color);
}

.account-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: var(--space-sm);
  margin: 0;
  list-style: none;
}

.account-item {
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  padding: 10px 14px;
  background: var(--surface-color);
  cursor: pointer;
  transition: all var(--transition-fast);
}

.account-item:hover {
  background: var(--hover-subtle);
  border-color: var(--border-strong);
  transform: translateX(2px);
}

.account-item.active {
  background: var(--selected-surface);
  border-color: var(--border-strong);
}

.account-item-chassis {
  display: flex;
  align-items: center;
  gap: 12px;
  position: relative;
}

.account-icon-orb {
  width: 36px;
  height: 36px;
  border-radius: var(--radius-md);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  background: var(--hover-subtle);
  color: var(--brand-navy);
  border: 1px solid var(--border-color);
}

.account-icon-orb svg {
  width: 17px;
  height: 17px;
}

.account-info {
  flex: 1;
  min-width: 0;
}

.account-name-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.account-name {
  font-weight: var(--weight-bold);
  font-size: var(--text-md);
  color: var(--brand-navy);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.account-type-badge {
  font-size: var(--text-xs);
  font-weight: var(--weight-bold);
  background: var(--hover-subtle);
  color: var(--brand-navy);
  padding: 2px 6px;
  border-radius: var(--radius-sm);
  border: 1px solid var(--border-color);
  white-space: nowrap;
}

.account-balance-row {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 2px;
  font-size: var(--text-base);
  color: var(--text-muted);
}

.account-balance {
  font-weight: var(--weight-bold);
  color: var(--text-main);
  font-variant-numeric: tabular-nums;
}

.account-institution {
  overflow: hidden;
  color: var(--text-muted);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.active-indicator {
  width: 6px;
  height: 6px;
  border-radius: var(--radius-full);
  background: var(--primary);
  opacity: 0;
  transition: opacity var(--transition-fast);
}

.account-item.active .active-indicator {
  opacity: 1;
  box-shadow: 0 0 6px var(--primary);
}

/* Right Panel */
.edit-panel {
  padding: 0;
  overflow: hidden;
}

.edit-panel-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: var(--space-md) var(--space-lg);
  border-bottom: 1px solid var(--border-color);
}

.edit-panel-header h2 {
  font-size: var(--text-xl);
  font-weight: var(--weight-bold);
  color: var(--brand-navy);
}

.badge-account-id {
  font-size: var(--text-sm);
  font-weight: var(--weight-bold);
  font-family: monospace;
  color: var(--text-muted);
  background: var(--hover-subtle);
  padding: 2px 6px;
  border-radius: var(--radius-sm);
  border: 1px solid var(--border-color);
}

.edit-form {
  padding: var(--space-md) var(--space-lg);
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
}

.form-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--space-md);
}

.form-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.form-group label {
  font-size: var(--text-base);
  font-weight: var(--weight-bold);
  color: var(--text-muted);
}

.input-text,
.input-select {
  padding: 8px 12px;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-md);
  font: inherit;
  font-size: var(--text-md);
  background: var(--surface-color);
  color: var(--text-main);
  transition: all var(--transition-fast);
  width: 100%;
}

.input-text:focus,
.input-select:focus {
  border-color: var(--primary);
  box-shadow: var(--ring-focus);
  outline: none;
}

.disabled-input {
  background: var(--hover-subtle);
  color: var(--text-muted);
  cursor: not-allowed;
  border-color: var(--border-color);
}

.field-help {
  font-size: var(--text-sm);
  color: var(--text-muted);
  margin-top: 4px;
}

.input-prefix-wrapper {
  position: relative;
  display: flex;
  align-items: center;
}

.input-prefix {
  position: absolute;
  left: 12px;
  color: var(--text-muted);
  font-weight: var(--weight-bold);
  font-size: var(--text-md);
  pointer-events: none;
}

.prefixed-input {
  padding-left: 26px !important;
}

.form-feedback {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  border-radius: var(--radius-md);
  font-size: var(--text-md);
  border: 1px solid;
}

.form-feedback svg {
  width: 16px;
  height: 16px;
  flex-shrink: 0;
}

.error-message {
  color: var(--danger-strong);
  background: var(--danger-surface);
  border-color: var(--danger-border);
}

.success-message {
  color: var(--success-strong);
  background: var(--success-surface);
  border-color: var(--success-border);
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 4px;
}


/* Empty State & Feedback */
.empty-state {
  padding: 60px 20px;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  max-width: 320px;
  margin: 0 auto;
}

.empty-icon-box {
  width: 46px;
  height: 46px;
  border-radius: var(--radius-full);
  background: var(--hover-subtle);
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-muted);
  margin-bottom: 12px;
}

.empty-icon-box svg {
  width: 22px;
  height: 22px;
}

.empty-state h3 {
  font-size: var(--text-lg);
  font-weight: var(--weight-bold);
  color: var(--brand-navy);
  margin-bottom: 4px;
}

.empty-state p {
  font-size: var(--text-base);
  color: var(--text-muted);
}

.state-message {
  padding: 40px 20px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-md);
  color: var(--text-muted);
}

.empty-accounts-view {
  padding: 40px 20px;
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  font-size: var(--text-base);
  color: var(--text-muted);
}


.spinner {
  width: 30px;
  height: 30px;
  border: 3px solid var(--border-color);
  border-top-color: var(--primary);
  border-radius: var(--radius-full);
  animation: spin 0.7s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

/* Modal Dialog */
.modal-backdrop {
  position: fixed;
  inset: 0;
  background: var(--scrim);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
  padding: var(--space-md);
}

.modal-card {
  width: 100%;
  max-width: 460px;
  box-shadow: var(--shadow-overlay);
  padding: var(--space-lg);
}

.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--space-md);
  padding-bottom: var(--space-sm);
  border-bottom: 1px solid var(--border-color);
}

.modal-header h3 {
  font-size: var(--text-xl);
  font-weight: var(--weight-bold);
  color: var(--brand-navy);
}


.create-form {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
}

.modal-footer {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-sm);
  margin-top: var(--space-sm);
}

.visually-hidden {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}

/* Responsive */
@media (max-width: 900px) {
  .content-grid {
    grid-template-columns: 1fr;
  }

  .bank-panel-grid {
    grid-template-columns: 1fr;
  }

  .import-details-row {
    grid-template-columns: 1fr;
  }

  .import-footer {
    flex-direction: column;
    align-items: stretch;
  }

  .import-actions {
    justify-content: flex-end;
  }
}

@media (max-width: 640px) {
  .page-header {
    flex-direction: column;
    align-items: flex-start;
  }

  .header-actions {
    width: 100%;
  }

  .header-actions .btn-lg {
    flex: 1;
  }

  .form-row {
    grid-template-columns: 1fr;
  }

  .bank-panel-heading {
    flex-direction: column;
  }

  .bank-connection-details {
    grid-template-columns: 1fr;
  }
}

@media (prefers-reduced-motion: reduce) {
  .stagger-enter,
  .spinner,
  .panel-expand-enter-active,
  .panel-expand-leave-active {
    animation: none !important;
    transition: none !important;
    transform: none !important;
  }
}
</style>
