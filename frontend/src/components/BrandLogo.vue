<template>
  <div class="brand-logo" :class="[variant, { collapsed }]">
    <div class="logo-mark">
      <svg viewBox="0 0 64 64" fill="none" xmlns="http://www.w3.org/2000/svg">
        <defs>
          <linearGradient id="brand-g1" x1="6" y1="4" x2="58" y2="60" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stop-color="#3B82F6" />
            <stop offset="55%" stop-color="#2563EB" />
            <stop offset="100%" stop-color="#0EA5E9" />
          </linearGradient>
          <linearGradient id="brand-g2" x1="18" y1="46" x2="48" y2="16" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stop-color="#34D399" />
            <stop offset="100%" stop-color="#A7F3D0" />
          </linearGradient>
        </defs>
        <rect x="4" y="4" width="56" height="56" rx="16" fill="url(#brand-g1)" />
        <path
          d="M32 14L48 23V41L32 50L16 41V23L32 14Z"
          fill="rgba(255,255,255,0.14)"
          stroke="rgba(255,255,255,0.88)"
          stroke-width="2.2"
          stroke-linejoin="round"
        />
        <path
          d="M16 23L32 32L48 23"
          stroke="rgba(255,255,255,0.75)"
          stroke-width="2.2"
          stroke-linecap="round"
          stroke-linejoin="round"
        />
        <path d="M32 32V50" stroke="rgba(255,255,255,0.75)" stroke-width="2.2" stroke-linecap="round" />
        <path
          d="M21 37L29 30L35 34L44 23"
          stroke="url(#brand-g2)"
          stroke-width="3.2"
          stroke-linecap="round"
          stroke-linejoin="round"
        />
        <circle cx="44" cy="23" r="3" fill="#6EE7B7" />
      </svg>
    </div>
    <div v-if="!collapsed" class="logo-text">
      <div class="logo-title">
        生意通
        <span class="logo-pill">SaaS</span>
      </div>
      <div class="logo-sub">智能进销存 · 业财一体</div>
    </div>
  </div>
</template>

<script setup lang="ts">
withDefaults(
  defineProps<{
    variant?: 'light' | 'dark'
    collapsed?: boolean
  }>(),
  {
    variant: 'light',
    collapsed: false
  }
)
</script>

<style scoped>
.brand-logo {
  display: inline-flex;
  align-items: center;
  gap: 11px;
  user-select: none;
}

.logo-mark {
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  filter: drop-shadow(0 6px 14px rgba(37, 99, 235, 0.28));
}

.logo-mark svg {
  width: 100%;
  height: 100%;
  display: block;
}

.logo-text {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
}

.logo-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 18px;
  font-weight: 800;
  letter-spacing: 0.02em;
  color: #0f172a;
}

.logo-pill {
  font-size: 10px;
  font-weight: 700;
  padding: 2px 6px;
  border-radius: 999px;
  background: linear-gradient(135deg, #eff6ff 0%, #dbeafe 100%);
  color: #1d4ed8;
  letter-spacing: 0.04em;
}

.logo-sub {
  font-size: 11px;
  color: #64748b;
  margin-top: 2px;
}

.brand-logo.dark .logo-title {
  color: #ffffff;
}

.brand-logo.dark .logo-pill {
  background: rgba(56, 189, 248, 0.2);
  color: #7dd3fc;
}

.brand-logo.dark .logo-sub {
  color: rgba(226, 232, 240, 0.72);
}
</style>
