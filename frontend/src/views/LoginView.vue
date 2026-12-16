<template>
  <div class="login-shell">
    <!-- 左侧：商业品牌视觉主画布 -->
    <section class="hero-panel">
      <img class="hero-bg-img" src="/images/login-hero.jpg" alt="生意通智能进销存主视觉" />
      <div class="hero-overlay"></div>

      <div class="hero-content">
        <BrandLogo variant="dark" />

        <div class="hero-copy">
          <div class="hero-eyebrow">
            <span class="pulse-dot"></span>
            新一代多租户商贸进销存 SaaS
          </div>
          <h1>
            生意通，让每一笔进销存<br />
            <span class="hero-highlight">账实清晰、经营从容</span>
          </h1>
          <p>
            为商贸批发与成长型企业打造：严守多租户数据硬隔离、移动加权平均成本实时重算与极速表格录单体验，助你一眼看清货品、成本与资金。
          </p>

          <div class="feature-pills">
            <div class="feature-pill">
              <span class="pill-icon blue">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
              </span>
              <div>
                <strong>四重多租户隔离</strong>
                <span>企业与账套双边界硬防护</span>
              </div>
            </div>
            <div class="feature-pill">
              <span class="pill-icon emerald">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 17l6-6 4 4 8-8"/><path d="M17 7h4v4"/></svg>
              </span>
              <div>
                <strong>移动加权实时成本</strong>
                <span>原子过账 · 严禁负库存</span>
              </div>
            </div>
            <div class="feature-pill">
              <span class="pill-icon cyan">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="3"/><path d="M3 9h18M9 21V9"/></svg>
              </span>
              <div>
                <strong>极速表格开单</strong>
                <span>幂等防重 · 草稿可追溯</span>
              </div>
            </div>
          </div>
        </div>

        <div class="hero-footer">
          <span>© 2026 生意通 ShengYiTong</span>
          <span>v0.1.0 · 企业级云端进销存</span>
        </div>
      </div>
    </section>

    <!-- 右侧：极净留白登录区 -->
    <section class="form-panel">
      <div class="form-container">
        <div class="mobile-brand">
          <BrandLogo variant="light" />
        </div>

        <div class="form-heading">
          <h2>欢迎登录生意通</h2>
          <p>请输入企业编码与员工账号，进入专属云端账套</p>
        </div>

        <!-- 双租户快速切换体验卡 -->
        <div class="demo-switcher">
          <div class="switcher-label">演示租户一键填充（体验多租户隔离）</div>
          <div class="switcher-cards three">
            <button
              type="button"
              class="tenant-chip"
              :class="{ active: form.tenantCode === 'DEMO_A' }"
              @click="fill('DEMO_A', 'admin_a')"
            >
              <span class="chip-avatar a">演</span>
              <span class="chip-info">
                <strong>生意通演示商贸</strong>
                <small>DEMO_A · 已启用</small>
              </span>
            </button>
            <button
              type="button"
              class="tenant-chip"
              :class="{ active: form.tenantCode === 'DEMO_B' }"
              @click="fill('DEMO_B', 'admin_b')"
            >
              <span class="chip-avatar b">对</span>
              <span class="chip-info">
                <strong>对照企业科技</strong>
                <small>DEMO_B · 隔离</small>
              </span>
            </button>
            <button
              type="button"
              class="tenant-chip"
              :class="{ active: form.tenantCode === 'INIT_DEMO' }"
              @click="fill('INIT_DEMO', 'admin_init')"
            >
              <span class="chip-avatar c">新</span>
              <span class="chip-info">
                <strong>新开张示范账套</strong>
                <small>INIT_DEMO · 待建账</small>
              </span>
            </button>
          </div>
          <button type="button" class="platform-login" @click="fill('PLATFORM', 'platform_admin')">
            平台运营入口（PLATFORM / platform_admin）
          </button>
        </div>

        <el-form :model="form" label-position="top" size="large" class="login-form" @submit.prevent="onSubmit">
          <el-form-item label="企业编码">
            <el-input v-model="form.tenantCode" placeholder="请输入企业编码，如 DEMO_A" clearable>
              <template #prefix>
                <svg class="input-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8">
                  <path d="M3 21h18M5 21V7l7-4 7 4v14M9 9h1M14 9h1M9 13h1M14 13h1M9 17h6" />
                </svg>
              </template>
            </el-input>
          </el-form-item>

          <el-form-item label="登录账号">
            <el-input v-model="form.username" placeholder="请输入用户名或手机号" clearable>
              <template #prefix>
                <svg class="input-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8">
                  <circle cx="12" cy="8" r="4" />
                  <path d="M4 20c0-4 3.6-7 8-7s8 3 8 7" />
                </svg>
              </template>
            </el-input>
          </el-form-item>

          <el-form-item label="登录密码">
            <el-input v-model="form.password" type="password" show-password placeholder="请输入密码">
              <template #prefix>
                <svg class="input-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8">
                  <rect x="4" y="11" width="16" height="10" rx="2" />
                  <path d="M8 11V7a4 4 0 0 1 8 0v4" />
                </svg>
              </template>
            </el-input>
          </el-form-item>

          <el-button type="primary" native-type="submit" :loading="loading" class="submit-btn">
            立即进入工作台
          </el-button>
        </el-form>

        <div class="security-note">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
            <path d="m9 12 2 2 4-4" />
          </svg>
          会话由服务端 Redis 托管 · 密码经 BCrypt 加密传输
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'
import BrandLogo from '../components/BrandLogo.vue'

const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const form = reactive({
  tenantCode: 'DEMO_A',
  username: 'admin_a',
  password: 'Admin@123'
})

function fill(tenantCode: string, username: string) {
  form.tenantCode = tenantCode
  form.username = username
  form.password = 'Admin@123'
}

async function onSubmit() {
  loading.value = true
  try {
    await auth.login(form.tenantCode.trim(), form.username.trim(), form.password)
    ElMessage.success('欢迎回来，已进入生意通工作台')
    await router.push('/dashboard')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-shell {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 1.25fr 1fr;
  background: #ffffff;
}

.hero-panel {
  position: relative;
  overflow: hidden;
  background: #0b1636;
  color: #ffffff;
}

.hero-bg-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: center 35%;
  transform: scale(1.03);
  filter: saturate(1.08);
}

.hero-overlay {
  position: absolute;
  inset: 0;
  background: linear-gradient(
    180deg,
    rgba(9, 20, 52, 0.56) 0%,
    rgba(9, 20, 52, 0.34) 40%,
    rgba(7, 15, 40, 0.92) 86%,
    rgba(7, 15, 40, 0.97) 100%
  );
}

.hero-content {
  position: relative;
  z-index: 2;
  height: 100%;
  padding: 40px 48px 34px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.hero-copy {
  margin-top: auto;
  padding-top: 120px;
}

.hero-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 14px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  color: #bfdbfe;
  background: rgba(37, 99, 235, 0.25);
  border: 1px solid rgba(147, 197, 253, 0.3);
  backdrop-filter: blur(10px);
  margin-bottom: 18px;
}

.pulse-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #34d399;
  box-shadow: 0 0 0 4px rgba(52, 211, 153, 0.25);
}

.hero-copy h1 {
  margin: 0 0 14px;
  font-size: 36px;
  line-height: 1.24;
  font-weight: 800;
  letter-spacing: -0.015em;
}

.hero-highlight {
  background: linear-gradient(90deg, #60a5fa 0%, #34d399 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.hero-copy p {
  margin: 0 0 28px;
  max-width: 540px;
  font-size: 14.5px;
  line-height: 1.72;
  color: rgba(226, 232, 240, 0.84);
}

.feature-pills {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.feature-pill {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 12px 14px;
  border-radius: 14px;
  background: rgba(15, 23, 42, 0.56);
  border: 1px solid rgba(148, 163, 184, 0.2);
  backdrop-filter: blur(14px);
}

.feature-pill strong {
  display: block;
  font-size: 13px;
  font-weight: 700;
  color: #f8fafc;
}

.feature-pill span:last-child {
  display: block;
  font-size: 11.5px;
  color: rgba(203, 213, 225, 0.78);
  margin-top: 2px;
}

.pill-icon {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.pill-icon svg {
  width: 16px;
  height: 16px;
}

.pill-icon.blue {
  background: rgba(59, 130, 246, 0.24);
  color: #93c5fd;
}

.pill-icon.emerald {
  background: rgba(16, 185, 129, 0.24);
  color: #6ee7b7;
}

.pill-icon.cyan {
  background: rgba(14, 165, 233, 0.24);
  color: #7dd3fc;
}

.hero-footer {
  margin-top: 28px;
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: rgba(148, 163, 184, 0.8);
}

.form-panel {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 32px;
  background: radial-gradient(circle at top right, #f0f6ff 0%, #ffffff 55%);
}

.form-container {
  width: 100%;
  max-width: 420px;
}

.mobile-brand {
  display: none;
  margin-bottom: 24px;
}

.form-heading h2 {
  margin: 0;
  font-size: 26px;
  font-weight: 800;
  color: #0f172a;
}

.form-heading p {
  margin: 8px 0 24px;
  font-size: 14px;
  color: #64748b;
}

.demo-switcher {
  margin-bottom: 22px;
  padding: 14px;
  border-radius: 14px;
  background: #f8fafc;
  border: 1px solid #e8eef6;
}

.switcher-label {
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
  margin-bottom: 10px;
}

.platform-login {
  margin-top: 10px;
  border: none;
  background: transparent;
  color: #1a8cff;
  font-size: 12.5px;
  cursor: pointer;
  padding: 0;
}

.switcher-cards {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.switcher-cards.three {
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.chip-avatar.c {
  background: linear-gradient(135deg, #f59e0b 0%, #d97706 100%);
}

.tenant-chip {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 10px;
  border-radius: 11px;
  border: 1.5px solid #e2e8f0;
  background: #ffffff;
  cursor: pointer;
  text-align: left;
  transition: all 0.18s ease;
}

.tenant-chip:hover {
  border-color: #93c5fd;
  background: #f8fbff;
}

.tenant-chip.active {
  border-color: #2563eb;
  background: #eff6ff;
  box-shadow: 0 4px 12px rgba(37, 99, 235, 0.12);
}

.chip-avatar {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  font-weight: 700;
  font-size: 13px;
  color: #ffffff;
  flex-shrink: 0;
}

.chip-avatar.a {
  background: linear-gradient(135deg, #2563eb 0%, #0ea5e9 100%);
}

.chip-avatar.b {
  background: linear-gradient(135deg, #10b981 0%, #059669 100%);
}

.chip-info {
  min-width: 0;
}

.chip-info strong {
  display: block;
  font-size: 12.5px;
  color: #0f172a;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.chip-info small {
  display: block;
  font-size: 11px;
  color: #64748b;
  margin-top: 1px;
}

.login-form :deep(.el-form-item__label) {
  font-weight: 600;
  color: #334155;
  padding-bottom: 6px;
}

.input-icon {
  width: 17px;
  height: 17px;
  color: #94a3b8;
}

.submit-btn {
  width: 100%;
  height: 46px;
  margin-top: 6px;
  font-size: 15px;
  font-weight: 700;
  border-radius: 12px !important;
}

.security-note {
  margin-top: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  font-size: 12px;
  color: #94a3b8;
}

.security-note svg {
  width: 15px;
  height: 15px;
  color: #10b981;
}

@media (max-width: 1024px) {
  .login-shell {
    grid-template-columns: 1fr;
  }
  .hero-panel {
    display: none;
  }
  .mobile-brand {
    display: block;
  }
}
</style>
