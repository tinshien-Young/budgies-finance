<template>
  <main class="landing-page">
    <!-- Ambient Lighting Canvas -->
    <div class="ambient-glow glow-top" aria-hidden="true"></div>
    <div class="ambient-glow glow-bottom" aria-hidden="true"></div>

    <!-- Hero Section -->
    <section class="section hero-section">
      <div class="section-inner hero-inner">
        <h1 class="hero-headline" v-reveal>
          Track spending, budgets, and savings <span class="highlight-text">in one place.</span>
        </h1>

        <p class="hero-description" v-reveal="100">
          Budgies helps you understand where your money goes, monitor category spending,
          and build savings with clarity and control.
        </p>

        <!-- CTA Action Cluster -->
        <div class="hero-actions" v-reveal="180">
          <RouterLink to="/register" class="btn-primary hero-btn primary">
            <span>Get Started Free</span>
            <svg class="btn-arrow" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M3 8h10M9 4l4 4-4 4" />
            </svg>
          </RouterLink>

          <RouterLink to="/login" class="hero-btn secondary">
            <span>Sign In</span>
          </RouterLink>
        </div>

        <!-- Hero Preview Window -->
        <div class="hero-cockpit-frame" v-reveal="260">
          <!-- macOS Style Window Bar -->
          <div class="cockpit-bar">
            <div class="window-controls">
              <span class="dot close"></span>
              <span class="dot minimize"></span>
              <span class="dot maximize"></span>
            </div>
            <div class="window-tab">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <rect x="3" y="3" width="18" height="18" rx="2" ry="2"></rect>
                <line x1="3" y1="9" x2="21" y2="9"></line>
                <line x1="9" y1="21" x2="9" y2="9"></line>
              </svg>
              <span>budgies.app/dashboard</span>
            </div>
            <div class="window-spacer"></div>
          </div>

          <!-- Preview Metric Dock -->
          <div class="cockpit-content">
            <div class="kpi-dock">
              <div class="dock-item">
                <span class="dock-label">Net Worth</span>
                <span class="dock-value">$50,730.00</span>
                <span class="dock-trend positive">+8.4% this quarter</span>
              </div>
              <div class="dock-divider"></div>
              <div class="dock-item">
                <span class="dock-label">Monthly Income</span>
                <span class="dock-value text-success">$8,000.00</span>
                <span class="dock-trend">Salary + Deposits</span>
              </div>
              <div class="dock-divider"></div>
              <div class="dock-item">
                <span class="dock-label">Monthly Spend</span>
                <span class="dock-value text-danger">$4,500.00</span>
                <span class="dock-trend neutral">Under monthly budget</span>
              </div>
            </div>

            <!-- Floating Preview Badges -->
            <div class="floating-chip chip-left" aria-hidden="true">
              <div class="chip-icon success">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
              </div>
              <div class="chip-text">
                <strong>+$6,200.00 Deposit</strong>
                <small>Salary recorded</small>
              </div>
            </div>

            <div class="floating-chip chip-right" aria-hidden="true">
              <div class="chip-icon warning">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
              </div>
              <div class="chip-text">
                <strong>Groceries: $420 spent</strong>
                <small>Within budget limit</small>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- Bento Features Section -->
    <section class="section features-section">
      <div class="section-inner">
        <div class="features-header" v-reveal>
          <p class="eyebrow">Features</p>
          <h2 class="section-heading">Everything you need to manage your money.</h2>
          <p class="section-description">
            From flexible categorization to category spending caps, Budgies gives you clear visibility
            over your day-to-day finances.
          </p>
        </div>

        <!-- Bento Grid Layout -->
        <div class="bento-grid">
          <!-- Feature 1: Large Visual Showcase -->
          <article class="bento-card bento-wide card-surface" v-reveal="60">
            <div class="bento-content">
              <span class="feature-tag">Analytics</span>
              <h3>Visual Spending Insights</h3>
              <p>
                Every transaction automatically maps to its target category and total balance.
                Clean breakdowns clarify spending trends that bank statements make hard to see.
              </p>
              <ul class="feature-checklist">
                <li>
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                  <span>Real-time expense distribution across categories</span>
                </li>
                <li>
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                  <span>Historical net worth and cash flow trends</span>
                </li>
              </ul>
            </div>

            <div class="bento-visual">
              <img
                src="../assets/pie-chart-visual.png"
                alt="Expense breakdown by category: Rent, Groceries, Transport, Utilities and Entertainment."
                class="features-image"
                width="420"
                height="390"
              />
            </div>
          </article>

          <!-- Feature 2: Spending Limits -->
          <article class="bento-card card-surface" v-reveal="120">
            <div class="card-icon-orb warning">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <circle cx="12" cy="12" r="10"></circle>
                <line x1="12" y1="8" x2="12" y2="12"></line>
                <line x1="12" y1="16" x2="12.01" y2="16"></line>
              </svg>
            </div>
            <span class="feature-tag">Budget Limits</span>
            <h3>Per-Category Spending Caps</h3>
            <p>
              Assign limits to individual expense categories within your monthly budget and see how they
              add up against your total target before overspending happens.
            </p>
          </article>

          <!-- Feature 3: Categorization -->
          <article class="bento-card card-surface" v-reveal="180">
            <div class="card-icon-orb primary">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M4 3h13l3 3v15l-3-2-2 2-2-2-2 2-2-2-3 2V3z" />
                <path d="M8 8h8M8 12h8M8 16h4" />
              </svg>
            </div>
            <span class="feature-tag">Categorization</span>
            <h3>Flexible Classification</h3>
            <p>
              Quickly categorize or reassign transactions directly from your ledger. Separate income
              and expense categories cleanly to keep numbers accurate.
            </p>
          </article>

          <!-- Feature 4: CSV Import -->
          <article class="bento-card card-surface" v-reveal="240">
            <div class="card-icon-orb success">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                <polyline points="14 2 14 8 20 8"></polyline>
                <line x1="12" y1="18" x2="12" y2="12"></line>
                <line x1="9" y1="15" x2="15" y2="15"></line>
              </svg>
            </div>
            <span class="feature-tag">Statements</span>
            <h3>Bank CSV Statement Import</h3>
            <p>
              Upload transaction CSV exports from your bank. Budgies parses the statement and updates
              your account ledger in seconds.
            </p>
          </article>
        </div>
      </div>
    </section>

    <!-- Closing CTA Section -->
    <section class="section cta-section">
      <div class="section-inner cta-inner" v-reveal>
        <div class="cta-copy">
          <h2 class="cta-heading">Start tracking your money in minutes.</h2>
          <p class="cta-description">
            Create an account and begin organizing your income, expenses, and budget targets today.
          </p>
        </div>

        <div class="cta-action-dock">
          <RouterLink to="/register" class="hero-btn primary cta-button">
            <span>Create Free Account</span>
            <svg class="btn-arrow" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M3 8h10M9 4l4 4-4 4" />
            </svg>
          </RouterLink>
          <span class="cta-footnote">Free &bull; Fast setup &bull; Private</span>
        </div>
      </div>
    </section>
  </main>
</template>

<script setup lang="ts">
import { RouterLink } from 'vue-router'
</script>

<style scoped>
/*  Page Frame & Ambient Glows*/
.landing-page {
  position: relative;
  overflow-x: hidden;
  background-color: var(--bg-color);
  color: var(--text-main);
}

.ambient-glow {
  position: absolute;
  pointer-events: none;
  border-radius: 50%;
  filter: blur(120px);
  opacity: 0.55;
  z-index: 0;
}

.glow-top {
  width: 550px;
  height: 550px;
  top: -100px;
  right: -100px;
  background: radial-gradient(circle, var(--glow-primary) 0%, rgba(252, 163, 17, 0.04) 60%, transparent 80%);
}

.glow-bottom {
  width: 480px;
  height: 480px;
  bottom: 20%;
  left: -80px;
  background: radial-gradient(circle, rgba(20, 33, 61, 0.08) 0%, transparent 70%);
}

/* Hero Section */
.hero-section {
  position: relative;
  z-index: 1;
  padding-top: clamp(48px, 8svh, 96px);
  padding-bottom: clamp(48px, 8svh, 96px);
  background: linear-gradient(to bottom, transparent 60%, var(--surface-color) 100%);
}

.hero-inner {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

.hero-headline {
  max-width: 22ch;
  font-size: clamp(2.3rem, 5vw, 4rem);
  font-weight: 900;
  line-height: 1.08;
  letter-spacing: -0.035em;
  color: var(--brand-navy);
}

.highlight-text {
  background: linear-gradient(135deg, var(--brand-orange) 0%, #D97706 100%);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  display: inline;
}

.hero-description {
  max-width: 56ch;
  margin-top: clamp(16px, 2.5svh, 22px);
  font-size: clamp(1rem, 1.7vw, 1.18rem);
  line-height: 1.55;
  color: var(--text-muted);
}

.hero-actions {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--space-md);
  margin-top: clamp(24px, 3.5svh, 36px);
  flex-wrap: wrap;
}

.hero-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 13px 26px;
  border-radius: 999px;
  font-size: 0.95rem;
  font-weight: 700;
  text-decoration: none;
  transition: transform var(--transition-fast), box-shadow var(--transition-fast), background-color var(--transition-fast);
}

.hero-btn.primary {
  background: var(--primary);
  color: var(--primary-contrast);
  box-shadow: var(--shadow-primary);
}

.hero-btn.primary:hover {
  background: var(--primary-hover);
  transform: translateY(-2px);
  box-shadow: var(--shadow-primary-strong);
}

.hero-btn.secondary {
  background: var(--surface-color);
  color: var(--brand-navy);
  border: 1px solid var(--border-strong);
  box-shadow: var(--shadow-card);
}

.hero-btn.secondary:hover {
  background: var(--hover-subtle);
  border-color: var(--brand-navy);
  transform: translateY(-2px);
}

.btn-arrow {
  width: 15px;
  height: 15px;
  transition: transform var(--transition-fast);
}

.hero-btn.primary:hover .btn-arrow {
  transform: translateX(3px);
}

/* Hero Preview Window */
.hero-cockpit-frame {
  width: 100%;
  max-width: 820px;
  margin-top: clamp(36px, 5svh, 54px);
  background: var(--surface-color);
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-lg);
  box-shadow: 0 24px 60px rgba(20, 33, 61, 0.1);
  position: relative;
  overflow: visible;
}

.cockpit-bar {
  height: 38px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 16px;
  background: var(--hover-subtle);
  border-bottom: 1px solid var(--border-color);
  border-top-left-radius: var(--radius-lg);
  border-top-right-radius: var(--radius-lg);
}

.window-controls {
  display: flex;
  align-items: center;
  gap: 7px;
}

.dot {
  width: 11px;
  height: 11px;
  border-radius: 50%;
}

.dot.close { background-color: #EF4444; }
.dot.minimize { background-color: #F59E0B; }
.dot.maximize { background-color: #10B981; }

.window-tab {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 0.75rem;
  font-family: monospace;
  color: var(--text-muted);
  background: var(--surface-color);
  padding: 4px 14px;
  border-radius: 6px;
  border: 1px solid var(--border-color);
}

.window-tab svg {
  width: 13px;
  height: 13px;
  color: var(--primary);
}

.window-spacer {
  width: 48px;
}

.cockpit-content {
  padding: var(--space-xl) var(--space-lg);
  position: relative;
}

.kpi-dock {
  display: grid;
  grid-template-columns: 1fr auto 1fr auto 1fr;
  align-items: center;
  gap: var(--space-md);
}

.dock-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  text-align: center;
}

.dock-label {
  font-size: 0.78rem;
  font-weight: 800;
  text-transform: uppercase;
  letter-spacing: 0.05em;
  color: var(--text-muted);
}

.dock-value {
  font-size: 1.8rem;
  font-weight: 900;
  color: var(--brand-navy);
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.02em;
}

.dock-trend {
  font-size: 0.78rem;
  font-weight: 700;
  color: var(--text-muted);
}

.dock-trend.positive {
  color: var(--success);
}

.dock-divider {
  width: 1px;
  height: 48px;
  background: var(--border-color);
}

/* Floating Micro Badges */
.floating-chip {
  position: absolute;
  background: var(--surface-color);
  border: 1px solid var(--border-strong);
  box-shadow: 0 12px 28px rgba(20, 33, 61, 0.12);
  padding: 8px 14px;
  border-radius: 999px;
  display: flex;
  align-items: center;
  gap: 10px;
  text-align: left;
  animation: float 4s ease-in-out infinite;
}

.chip-left {
  left: -20px;
  bottom: -16px;
  animation-delay: 0s;
}

.chip-right {
  right: -20px;
  top: -16px;
  animation-delay: 2s;
}

@keyframes float {
  0%, 100% { transform: translateY(0); }
  50% { transform: translateY(-6px); }
}

.chip-icon {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.chip-icon svg {
  width: 14px;
  height: 14px;
}

.chip-icon.success {
  background: var(--success-surface);
  color: var(--success);
}

.chip-icon.warning {
  background: var(--glow-primary);
  color: var(--primary);
}

.chip-text {
  display: flex;
  flex-direction: column;
}

.chip-text strong {
  font-size: 0.8rem;
  color: var(--brand-navy);
}

.chip-text small {
  font-size: 0.7rem;
  color: var(--text-muted);
}

/* Features Bento Section */
.features-section {
  position: relative;
  z-index: 1;
  background-color: var(--surface-color);
  border-top: 1px solid var(--border-color);
}

.features-header {
  text-align: center;
  max-width: 680px;
  margin: 0 auto clamp(36px, 5vw, 64px);
}

.eyebrow {
  color: var(--primary);
  font-size: 0.82rem;
  font-weight: 800;
  letter-spacing: 0.12em;
  text-transform: uppercase;
  margin-bottom: 8px;
}

.section-heading {
  font-size: clamp(1.9rem, 3.8vw, 2.8rem);
  font-weight: 900;
  color: var(--brand-navy);
  line-height: 1.12;
  letter-spacing: -0.035em;
}

.section-description {
  margin-top: 12px;
  font-size: 1.05rem;
  color: var(--text-muted);
  line-height: 1.5;
}

.bento-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: var(--space-lg);
}

.bento-card {
  padding: var(--space-lg);
  border-radius: var(--radius-lg);
  display: flex;
  flex-direction: column;
  position: relative;
  transition: transform var(--transition-fast), box-shadow var(--transition-fast), border-color var(--transition-fast);
}

.bento-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 16px 36px rgba(20, 33, 61, 0.08);
  border-color: var(--border-strong);
}

.bento-wide {
  grid-column: 1 / -1;
  display: grid;
  grid-template-columns: 1.2fr 0.8fr;
  align-items: center;
  gap: var(--space-xl);
  padding: var(--space-xl);
  background: linear-gradient(135deg, var(--surface-color) 0%, var(--hover-subtle) 100%);
}

.bento-content {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.feature-tag {
  font-size: 0.72rem;
  font-weight: 800;
  color: var(--brand-navy);
  text-transform: uppercase;
  letter-spacing: 0.08em;
  background: var(--hover-subtle);
  border: 1px solid var(--border-color);
  padding: 3px 9px;
  border-radius: 999px;
  width: fit-content;
}

.bento-card h3 {
  font-size: 1.35rem;
  font-weight: 800;
  color: var(--brand-navy);
  letter-spacing: -0.02em;
}

.bento-card p {
  color: var(--text-muted);
  font-size: 0.95rem;
  line-height: 1.55;
}

.feature-checklist {
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 8px;
}

.feature-checklist li {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 0.9rem;
  font-weight: 600;
  color: var(--brand-navy);
}

.feature-checklist svg {
  width: 16px;
  height: 16px;
  color: var(--primary);
  flex-shrink: 0;
}

.bento-visual {
  display: flex;
  justify-content: center;
}

.features-image {
  max-width: 100%;
  height: auto;
  border-radius: var(--radius-md);
  border: 1px solid var(--border-color);
  box-shadow: var(--shadow-card);
  transition: transform var(--transition-fast);
}

.bento-card:hover .features-image {
  transform: scale(1.02);
}

.card-icon-orb {
  width: 44px;
  height: 44px;
  border-radius: var(--radius-md);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: var(--space-md);
}

.card-icon-orb svg {
  width: 22px;
  height: 22px;
}

.card-icon-orb.primary {
  background: var(--glow-primary);
  color: var(--brand-orange);
}

.card-icon-orb.warning {
  background: rgba(252, 163, 17, 0.15);
  color: #B45309;
}

.card-icon-orb.success {
  background: var(--success-surface);
  color: var(--success);
}

/* Closing CTA Section */
.cta-section {
  background-color: var(--brand-navy);
  color: var(--brand-white);
  position: relative;
  overflow: hidden;
}

.cta-section::before {
  content: '';
  position: absolute;
  top: -150px;
  right: -100px;
  width: 450px;
  height: 450px;
  border-radius: 50%;
  background: radial-gradient(circle, var(--glow-primary) 0%, transparent 70%);
  pointer-events: none;
}

.cta-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-xl);
  flex-wrap: wrap;
  position: relative;
  z-index: 1;
}

.cta-copy {
  max-width: 580px;
}

.cta-heading {
  font-size: clamp(1.9rem, 3.4vw, 2.7rem);
  font-weight: 900;
  line-height: 1.1;
  letter-spacing: -0.035em;
  color: var(--brand-white);
}

.cta-description {
  margin-top: 14px;
  color: var(--brand-gray);
  font-size: 1.05rem;
  line-height: 1.5;
}

.cta-action-dock {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
}

.cta-button {
  padding: 16px 32px;
  font-size: 1.05rem;
}

.cta-footnote {
  font-size: 0.75rem;
  color: rgba(255, 255, 255, 0.6);
  letter-spacing: 0.02em;
}

.text-danger { color: var(--danger) !important; }
.text-success { color: var(--success) !important; }

/* Responsive Adaptations */
@media (max-width: 1024px) {
  .bento-grid {
    grid-template-columns: 1fr;
  }

  .bento-wide {
    grid-template-columns: 1fr;
  }

  .bento-visual {
    order: -1;
  }
}

@media (max-width: 768px) {
  .cockpit-content {
    padding: var(--space-md);
  }

  .kpi-dock {
    grid-template-columns: 1fr;
    gap: var(--space-sm);
  }

  .dock-divider {
    display: none;
  }

  .floating-chip {
    display: none;
  }

  .cta-inner {
    flex-direction: column;
    align-items: flex-start;
  }

  .hero-actions {
    width: 100%;
    flex-direction: column;
  }

  .hero-btn {
    width: 100%;
  }
}

@media (prefers-reduced-motion: reduce) {
  .floating-chip {
    animation: none !important;
  }

  .hero-btn,
  .bento-card,
  .features-image {
    transition: none !important;
    transform: none !important;
  }
}
</style>