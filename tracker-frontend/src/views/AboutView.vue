<template>
  <main class="about-page">
    <div class="ambient-glow glow-top" aria-hidden="true"></div>
    <div class="ambient-glow glow-bottom" aria-hidden="true"></div>

    <div class="about-container">
      <section class="hero-narrative-section stagger-enter" style="--delay: 0ms">
        <div class="badge-pill">
          <span class="badge-dot"></span>
          <span>Personal finance</span>
        </div>

        <h1 class="hero-title">About Budgies</h1>

        <div class="lead-prose">
          <p class="lead-text">
            Record income and expenses, import bank statements from CSV files, and set spending limits for each category.
          </p>
          <p class="secondary-text">
            Compare your spending with your budget and track how much you have saved toward each goal.
          </p>
        </div>
      </section>


      <section class="section-block stagger-enter" style="--delay: 90ms">
        <div class="section-title-wrap">
          <span class="section-eyebrow">Platform Highlights</span>
          <h2 class="section-heading">Core Capabilities</h2>
        </div>

        <div class="capabilities-grid">
          <article class="capability-card card-surface">
            <div class="icon-orb primary">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M4 3h13l3 3v15l-3-2-2 2-2-2-2 2-2-2-3 2V3z" />
                <path d="M8 8h8M8 12h8M8 16h4" />
              </svg>
            </div>
            <h3>Transaction Ledger</h3>
            <p>
              Log income and expenses with explicit dates, accounts, and custom or system categories to keep your
              financial history organized and searchable.
            </p>
          </article>

          <article class="capability-card card-surface">
            <div class="icon-orb success">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                <polyline points="14 2 14 8 20 8"></polyline>
                <line x1="12" y1="18" x2="12" y2="12"></line>
                <line x1="9" y1="15" x2="15" y2="15"></line>
              </svg>
            </div>
            <h3>Bank CSV Statement Import</h3>
            <p>
              Upload exported CSV statements directly from your bank. Built-in schema validation parses your records
              and updates your account ledger with zero manual entry.
            </p>
          </article>

          <article class="capability-card card-surface">
            <div class="icon-orb warning">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <circle cx="12" cy="12" r="10"></circle>
                <line x1="12" y1="8" x2="12" y2="12"></line>
                <line x1="12" y1="16" x2="12.01" y2="16"></line>
              </svg>
            </div>
            <h3>Per-Category Spending Caps</h3>
            <p>
              Assign distinct monthly limits to individual expense categories. Real-time visual progress bars flag
              over-allocated budgets before deficit spending occurs.
            </p>
          </article>

          <article class="capability-card card-surface">
            <div class="icon-orb neutral">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M3 21h18"></path>
                <path d="M6 21V11M11 21V5M16 21v-7M21 21V9"></path>
              </svg>
            </div>
            <h3>Cash Flow & Net Worth Analytics</h3>
            <p>
              Visualize income vs. expense ratios and net worth trajectory across customizable horizons, turning raw figures
              into clear, actionable insights.
            </p>
          </article>
        </div>
      </section>


      <section class="section-block team-section stagger-enter" style="--delay: 160ms">
        <div class="team-compact-header">
          <span class="team-label">Project Team</span>
          <span class="team-pill">5 Contributors</span>
        </div>

        <div class="team-roster">
          <div v-for="member in team" :key="member.name" class="team-card">
            <span class="member-avatar">{{ member.initials }}</span>
            <div class="member-details">
              <strong class="member-name">{{ member.name }}</strong>
              <span class="member-role">{{ member.role }}</span>
            </div>
          </div>
        </div>
      </section>
    </div>
  </main>
</template>

<script setup lang="ts">
interface TeamMember {
  name: string
  role: string
  initials: string
}

const team: TeamMember[] = [
  { name: 'Edbert', role: 'Fullstack & PM', initials: 'EB' },
  { name: 'Yizhen', role: 'Backend', initials: 'YZ' },
  { name: 'David', role: 'Backend', initials: 'DV' },
  { name: 'Edward', role: 'Frontend', initials: 'EW' },
  { name: 'Amogh', role: 'Frontend', initials: 'AG' }
]
</script>

<style scoped>
/* Page Frame & Ambient Glows */
.about-page {
  position: relative;
  overflow-x: hidden;
  min-height: calc(100vh - var(--nav-height, 64px));
  min-height: calc(100dvh - var(--nav-height, 64px));
  padding: clamp(48px, 6vw, 84px) clamp(var(--space-md), 4vw, var(--space-xl));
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
  width: 580px;
  height: 580px;
  top: -100px;
  right: -100px;
  background: radial-gradient(circle, var(--glow-primary) 0%, rgba(252, 163, 17, 0.04) 60%, transparent 80%);
}

.glow-bottom {
  width: 480px;
  height: 480px;
  bottom: 0;
  left: -80px;
  background: radial-gradient(circle, rgba(20, 33, 61, 0.08) 0%, transparent 70%);
}

.about-container {
  position: relative;
  z-index: 1;
  max-width: 960px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: clamp(40px, 5.5vw, 64px);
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

/* Primary Focus: Hero Narrative*/
.hero-narrative-section {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  max-width: 820px;
}

.badge-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 4px 12px;
  background: var(--surface-color);
  border: 1px solid var(--border-color);
  border-radius: 999px;
  box-shadow: var(--shadow-card);
  font-size: 0.76rem;
  font-weight: 700;
  color: var(--brand-navy);
  margin-bottom: var(--space-md);
}

.badge-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--primary);
  box-shadow: 0 0 6px var(--primary);
}

.hero-title {
  font-size: clamp(2.5rem, 5.5vw, 4rem);
  font-weight: 900;
  color: var(--brand-navy);
  letter-spacing: -0.04em;
  line-height: 1.05;
  margin-bottom: var(--space-lg);
}

.lead-prose {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
}

.lead-text {
  font-size: clamp(1.2rem, 2vw, 1.4rem);
  font-weight: 500;
  line-height: 1.55;
  color: var(--brand-navy);
  letter-spacing: -0.015em;
}

.secondary-text {
  font-size: clamp(1rem, 1.6vw, 1.1rem);
  line-height: 1.65;
  color: var(--text-muted);
}

/*Core Capabilities Grid*/
.section-block {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
}

.section-title-wrap {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.section-eyebrow {
  font-size: 0.75rem;
  font-weight: 800;
  text-transform: uppercase;
  letter-spacing: 0.08em;
  color: var(--primary);
}

.section-heading {
  font-size: clamp(1.5rem, 3vw, 2rem);
  font-weight: 800;
  color: var(--brand-navy);
  letter-spacing: -0.03em;
}

.capabilities-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-md);
}

.capability-card {
  padding: var(--space-lg);
  display: flex;
  flex-direction: column;
  gap: 8px;
  transition: transform var(--transition-fast), border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.capability-card:hover {
  transform: translateY(-2px);
  border-color: var(--border-strong);
  box-shadow: 0 10px 24px rgba(20, 33, 61, 0.06);
}

.capability-card h3 {
  font-size: 1.15rem;
  font-weight: 800;
  color: var(--brand-navy);
  letter-spacing: -0.02em;
}

.capability-card p {
  color: var(--text-muted);
  font-size: 0.92rem;
  line-height: 1.55;
}

.icon-orb {
  width: 40px;
  height: 40px;
  border-radius: var(--radius-md);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 4px;
  flex-shrink: 0;
}

.icon-orb svg {
  width: 20px;
  height: 20px;
}

.icon-orb.primary {
  background: var(--glow-primary);
  color: var(--primary);
  border: 1px solid rgba(252, 163, 17, 0.35);
}

.icon-orb.success {
  background: var(--success-surface);
  color: var(--success);
  border: 1px solid var(--success-border);
}

.icon-orb.warning {
  background: #FFFBEB;
  color: #B45309;
  border: 1px solid #FDE68A;
}

.icon-orb.neutral {
  background: var(--hover-subtle);
  color: var(--brand-navy);
  border: 1px solid var(--border-color);
}

/* Team*/
.team-section {
  padding-top: var(--space-sm);
  border-top: 1px solid var(--border-color);
}

.team-compact-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 4px;
}

.team-label {
  font-size: 0.8rem;
  font-weight: 800;
  text-transform: uppercase;
  letter-spacing: 0.06em;
  color: var(--text-muted);
}

.team-pill {
  font-size: 0.72rem;
  font-weight: 700;
  color: var(--text-muted);
  background: var(--hover-subtle);
  padding: 2px 8px;
  border-radius: 999px;
  border: 1px solid var(--border-color);
}

.team-roster {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(170px, 1fr));
  gap: var(--space-sm);
}

.team-card {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 12px;
  background: var(--surface-color);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  transition: background-color var(--transition-fast), border-color var(--transition-fast);
}

.team-card:hover {
  border-color: var(--border-strong);
  background: var(--hover-subtle);
}

.member-avatar {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: var(--brand-navy);
  color: var(--brand-white);
  font-size: 0.65rem;
  font-weight: 800;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.member-details {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.member-name {
  font-size: 0.84rem;
  color: var(--brand-navy);
  font-weight: 700;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.member-role {
  font-size: 0.72rem;
  color: var(--text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* Responsive Adaptations */
@media (max-width: 768px) {
  .capabilities-grid {
    grid-template-columns: 1fr;
  }
}

@media (prefers-reduced-motion: reduce) {
  .stagger-enter,
  .capability-card,
  .team-card {
    animation: none !important;
    transition: none !important;
    transform: none !important;
  }
}
</style>