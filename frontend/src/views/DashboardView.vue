<template>
  <div class="dashboard">
    <!-- 顶部视觉欢迎横幅（融合 3D 智慧仓储插画） -->
    <section class="welcome-banner">
      <div class="banner-text">
        <div class="banner-badge">
          <span class="dot"></span>
          {{ auth.user?.tenantName }} · {{ todayText }}
        </div>
        <h2>你好，{{ auth.user?.displayName }}，今天经营顺利！</h2>
        <p>
          生意通已为你接管商品档案、实时库存结存与移动加权成本计算。点击下方按钮即可快速建档或入库过账。
        </p>
        <div class="banner-actions">
          <el-button type="primary" size="large" @click="router.push('/inventory/other-stock-ins')">
            + 立即新建入库单
          </el-button>
          <el-button size="large" class="soft-btn" @click="router.push('/base/skus')">
            管理商品档案
          </el-button>
        </div>
      </div>

      <div class="banner-visual">
        <img src="/images/banner-warehouse.jpg" alt="生意通智慧仓储视觉插画" />
      </div>
    </section>

    <!-- 四大实时经营 KPI 指标卡 -->
    <section class="kpi-grid" v-loading="loading">
      <div class="kpi-card">
        <div class="kpi-top">
          <span class="kpi-label">商品档案总数</span>
          <span class="kpi-icon blue">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z" />
            </svg>
          </span>
        </div>
        <div class="kpi-value num">{{ skus.length }}</div>
        <div class="kpi-foot">
          <span class="foot-good">启用中 {{ enabledSkuCount }} 项</span>
          <span>SKU 档案实时同步</span>
        </div>
      </div>

      <div class="kpi-card">
        <div class="kpi-top">
          <span class="kpi-label">在库现存总量</span>
          <span class="kpi-icon cyan">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M3 9l9-6 9 6v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" />
              <path d="M9 22V12h6v10" />
            </svg>
          </span>
        </div>
        <div class="kpi-value num">{{ totalOnHandQty }}</div>
        <div class="kpi-foot">
          <span>覆盖 {{ warehouses.length }} 个仓库</span>
          <span>严格禁负库存</span>
        </div>
      </div>

      <div class="kpi-card">
        <div class="kpi-top">
          <span class="kpi-label">库存结存总成本</span>
          <span class="kpi-icon emerald">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M12 2v20M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6" />
            </svg>
          </span>
        </div>
        <div class="kpi-value num">¥ {{ totalInventoryCost }}</div>
        <div class="kpi-foot">
          <span class="foot-good">移动加权平均法</span>
          <span>账实实时一致</span>
        </div>
      </div>

      <div class="kpi-card">
        <div class="kpi-top">
          <span class="kpi-label">已过账入库单</span>
          <span class="kpi-icon amber">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
              <path d="M14 2v6h6M9 15l2 2 4-4" />
            </svg>
          </span>
        </div>
        <div class="kpi-value num">{{ postedDocCount }}</div>
        <div class="kpi-foot">
          <span>草稿待过账 {{ draftDocCount }} 张</span>
          <span>支持幂等过账</span>
        </div>
      </div>
    </section>

    <!-- 双栏数据洞察区 -->
    <section class="insight-grid">
      <!-- 左栏：库存成本分布可视化 -->
      <div class="syt-card panel-card">
        <div class="panel-head">
          <div>
            <h3>实时库存成本分布</h3>
            <p>按仓库 × 商品实时展示现存数量与移动加权结存成本</p>
          </div>
          <el-button link type="primary" @click="router.push('/inventory/other-stock-ins')">查看明细 →</el-button>
        </div>

        <div v-if="stockRows.length === 0" class="empty-visual">
          <svg viewBox="0 0 120 90" fill="none">
            <rect x="18" y="24" width="84" height="52" rx="12" fill="#EFF6FF" stroke="#BFDBFE" stroke-width="2" />
            <path d="M40 48h40M40 58h24" stroke="#93C5FD" stroke-width="3" stroke-linecap="round" />
            <circle cx="88" cy="24" r="13" fill="#2563EB" />
            <path d="M88 18v12M82 24h12" stroke="#fff" stroke-width="2.4" stroke-linecap="round" />
          </svg>
          <h4>当前还没有库存结存</h4>
          <p>去建一个商品并录入「其他入库单」过账，这里立刻呈现动态成本分布图。</p>
          <el-button type="primary" @click="router.push('/inventory/other-stock-ins')">去录第一张入库单</el-button>
        </div>

        <div v-else class="bar-list">
          <div v-for="item in stockRows" :key="`${item.warehouseId}-${item.skuId}`" class="bar-item">
            <div class="bar-meta">
              <div class="bar-title">
                <span class="wh-pill">{{ item.warehouseName }}</span>
                <strong>{{ item.skuName }}</strong>
                <span class="sku-code num">{{ item.skuCode }}</span>
              </div>
              <div class="bar-numbers num">
                <span class="qty">结存 {{ Number(item.onHandQty).toFixed(2) }}</span>
                <span class="cost">¥ {{ Number(item.totalCost).toFixed(2) }}</span>
              </div>
            </div>
            <div class="bar-track">
              <div class="bar-fill" :style="{ width: `${item.percent}%` }"></div>
            </div>
            <div class="bar-sub num">移动加权单位成本：¥ {{ Number(item.avgUnitCost).toFixed(4) }}</div>
          </div>
        </div>
      </div>

      <!-- 右栏：最近业务单据动态 & 进销存闭环蓝图 -->
      <div class="right-stack">
        <div class="syt-card panel-card">
          <div class="panel-head">
            <div>
              <h3>最近入库单动态</h3>
              <p>最新创建的草稿与已生效入库单据</p>
            </div>
            <el-button link type="primary" @click="loadDashboard">刷新</el-button>
          </div>

          <div v-if="docs.length === 0" class="mini-empty">
            暂无入库单记录，点击右上角「+ 快捷入库开单」即可体验。
          </div>
          <div v-else class="doc-timeline">
            <div v-for="doc in docs.slice(0, 5)" :key="doc.id" class="doc-row" @click="router.push('/inventory/other-stock-ins')">
              <div class="doc-dot" :class="doc.status === 'POSTED' ? 'posted' : 'draft'"></div>
              <div class="doc-main">
                <div class="doc-no num">{{ doc.docNo }}</div>
                <div class="doc-sub">{{ doc.bizDate }} · 数量 {{ Number(doc.totalQty).toFixed(2) }}</div>
              </div>
              <div class="doc-right">
                <div class="doc-amt num">¥ {{ Number(doc.totalAmount).toFixed(2) }}</div>
                <span class="status-chip" :class="doc.status === 'POSTED' ? 'posted' : 'draft'">
                  {{ doc.status === 'POSTED' ? '已过账' : '草稿' }}
                </span>
              </div>
            </div>
          </div>
        </div>

        <div class="syt-card panel-card flow-card">
          <div class="panel-head">
            <div>
              <h3>生意通 · 进销存闭环演进</h3>
              <p>按垂直切片逐步点亮全链路账务闭环</p>
            </div>
          </div>
          <div class="flow-steps">
            <div class="flow-step done" @click="router.push('/base/skus')">
              <span class="step-badge">S0</span>
              <div>
                <strong>商品档案 & 其他入库</strong>
                <span>已就绪 · 立即体验</span>
              </div>
            </div>
            <div class="flow-step done" @click="router.push('/system/options')">
              <span class="step-badge">S1</span>
              <div>
                <strong>系统管理 & 期初启用</strong>
                <span>已就绪 · 权限/模板/三类期初</span>
              </div>
            </div>
            <div class="flow-step">
              <span class="step-badge">S2-S3</span>
              <div>
                <strong>采购入库 & 销售出库</strong>
                <span>订单履约 · 应收应付核销</span>
              </div>
            </div>
            <div class="flow-step">
              <span class="step-badge">S4</span>
              <div>
                <strong>调拨盘点 & 期末锁账</strong>
                <span>收发存汇总 · 日月结对账</span>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'

defineOptions({ name: 'DashboardView' })
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { http, type ApiResponse, type PageResult } from '../api/http'

interface SkuItem { id: string; skuCode: string; skuName: string; status: string }
interface Warehouse { id: string; warehouseName: string }
interface DocHeader { id: string; docNo: string; bizDate: string; totalQty: string; totalAmount: string; status: string }
interface StockBalance { warehouseId: string; skuId: string; onHandQty: string; avgUnitCost: string; totalCost: string }

const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const skus = ref<SkuItem[]>([])
const warehouses = ref<Warehouse[]>([])
const docs = ref<DocHeader[]>([])
const balances = ref<StockBalance[]>([])

const todayText = new Intl.DateTimeFormat('zh-CN', {
  year: 'numeric',
  month: 'long',
  day: 'numeric',
  weekday: 'long'
}).format(new Date())

const enabledSkuCount = computed(() => skus.value.filter((s) => s.status === 'ENABLED').length)
const postedDocCount = computed(() => docs.value.filter((d) => d.status === 'POSTED').length)
const draftDocCount = computed(() => docs.value.filter((d) => d.status === 'DRAFT').length)

const totalOnHandQty = computed(() =>
  balances.value.reduce((sum, b) => sum + Number(b.onHandQty || 0), 0).toFixed(2)
)

const totalInventoryCost = computed(() =>
  balances.value.reduce((sum, b) => sum + Number(b.totalCost || 0), 0).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })
)

const stockRows = computed(() => {
  const whMap = new Map(warehouses.value.map((w) => [w.id, w.warehouseName]))
  const skuMap = new Map(skus.value.map((s) => [s.id, s]))
  const positive = balances.value.filter((b) => Number(b.onHandQty) > 0 || Number(b.totalCost) > 0)
  const maxCost = Math.max(...positive.map((b) => Number(b.totalCost || 0)), 1)
  return positive
    .map((b) => {
      const sku = skuMap.get(b.skuId)
      const costVal = Number(b.totalCost || 0)
      return {
        ...b,
        warehouseName: whMap.get(b.warehouseId) || `仓库#${b.warehouseId}`,
        skuCode: sku?.skuCode || '',
        skuName: sku?.skuName || `商品#${b.skuId}`,
        percent: Math.max(8, Math.round((costVal / maxCost) * 100))
      }
    })
    .sort((a, b) => Number(b.totalCost) - Number(a.totalCost))
    .slice(0, 6)
})

async function loadDashboard() {
  loading.value = true
  try {
    const [wRes, sRes, dRes, bRes] = await Promise.all([
      http.get<ApiResponse<Warehouse[]>>('/warehouses'),
      http.get<ApiResponse<PageResult<SkuItem>>>('/skus', { params: { page: 1, size: 100 } }),
      http.get<ApiResponse<PageResult<DocHeader>>>('/other-stock-ins', { params: { page: 1, size: 50 } }),
      http.get<ApiResponse<StockBalance[]>>('/stock-balances')
    ])
    warehouses.value = wRes.data.data
    skus.value = sRes.data.data.items
    docs.value = dRes.data.data.items
    balances.value = bRes.data.data
  } finally {
    loading.value = false
  }
}

onMounted(loadDashboard)
</script>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.welcome-banner {
  position: relative;
  border-radius: 20px;
  overflow: hidden;
  background: linear-gradient(120deg, #ffffff 0%, #f1f7ff 58%, #e6f2ff 100%);
  border: 1px solid rgba(37, 99, 235, 0.12);
  box-shadow: 0 12px 32px rgba(37, 99, 235, 0.07);
  display: grid;
  grid-template-columns: 1.25fr 1fr;
  min-height: 224px;
}

.banner-text {
  padding: 28px 32px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  z-index: 2;
}

.banner-badge {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  align-self: flex-start;
  padding: 5px 12px;
  border-radius: 999px;
  background: rgba(37, 99, 235, 0.08);
  color: #1d4ed8;
  font-size: 12px;
  font-weight: 600;
  margin-bottom: 12px;
}

.banner-badge .dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #10b981;
}

.banner-text h2 {
  margin: 0 0 10px;
  font-size: 24px;
  font-weight: 800;
  color: #0f172a;
  letter-spacing: -0.015em;
}

.banner-text p {
  margin: 0 0 20px;
  font-size: 14px;
  line-height: 1.68;
  color: #475569;
  max-width: 520px;
}

.banner-actions {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.soft-btn {
  background: #ffffff !important;
  border: 1px solid #cbd5e1 !important;
  color: #1e293b !important;
}

.banner-visual {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: flex-end;
}

.banner-visual::before {
  content: '';
  position: absolute;
  inset: 0;
  background: linear-gradient(90deg, #eff6ff 0%, rgba(239, 246, 255, 0) 28%);
  z-index: 1;
}

.banner-visual img {
  width: 100%;
  height: 100%;
  max-height: 248px;
  object-fit: cover;
  object-position: center;
  display: block;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.kpi-card {
  background: #ffffff;
  border: 1px solid var(--syt-border);
  border-radius: 16px;
  padding: 20px;
  box-shadow: var(--syt-shadow-sm);
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.kpi-card:hover {
  transform: translateY(-2px);
  box-shadow: var(--syt-shadow-md);
}

.kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.kpi-label {
  font-size: 13px;
  font-weight: 600;
  color: #64748b;
}

.kpi-icon {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  display: grid;
  place-items: center;
}

.kpi-icon svg {
  width: 19px;
  height: 19px;
}

.kpi-icon.blue { background: #eff6ff; color: #2563eb; }
.kpi-icon.cyan { background: #ecfeff; color: #0891b2; }
.kpi-icon.emerald { background: #ecfdf5; color: #059669; }
.kpi-icon.amber { background: #fffbeb; color: #d97706; }

.kpi-value {
  font-size: 28px;
  font-weight: 800;
  color: #0f172a;
  letter-spacing: -0.02em;
  margin-bottom: 10px;
}

.kpi-foot {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: #94a3b8;
}

.foot-good {
  color: #059669;
  font-weight: 600;
}

.insight-grid {
  display: grid;
  grid-template-columns: 1.3fr 1fr;
  gap: 20px;
  align-items: start;
}

.panel-card {
  padding: 22px 24px;
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 18px;
}

.panel-head h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}

.panel-head p {
  margin: 4px 0 0;
  font-size: 12.5px;
  color: #94a3b8;
}

.empty-visual {
  padding: 28px 16px 20px;
  text-align: center;
}

.empty-visual svg {
  width: 112px;
  height: 84px;
  margin-bottom: 12px;
}

.empty-visual h4 {
  margin: 0 0 6px;
  font-size: 15px;
  color: #1e293b;
}

.empty-visual p {
  margin: 0 auto 18px;
  max-width: 340px;
  font-size: 13px;
  color: #64748b;
  line-height: 1.6;
}

.bar-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.bar-item {
  padding: 12px 14px;
  border-radius: 12px;
  background: #f8fafc;
  border: 1px solid #eef2f7;
}

.bar-meta {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}

.bar-title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.wh-pill {
  font-size: 11px;
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 6px;
  background: #dbeafe;
  color: #1d4ed8;
  flex-shrink: 0;
}

.bar-title strong {
  font-size: 14px;
  color: #0f172a;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.sku-code {
  font-size: 12px;
  color: #94a3b8;
}

.bar-numbers {
  display: flex;
  align-items: baseline;
  gap: 12px;
  flex-shrink: 0;
}

.bar-numbers .qty {
  font-size: 12.5px;
  color: #64748b;
}

.bar-numbers .cost {
  font-size: 15px;
  font-weight: 800;
  color: #0f172a;
}

.bar-track {
  height: 8px;
  border-radius: 999px;
  background: #e2e8f0;
  overflow: hidden;
}

.bar-fill {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #2563eb 0%, #0ea5e9 60%, #10b981 100%);
  transition: width 0.35s ease;
}

.bar-sub {
  margin-top: 6px;
  font-size: 11.5px;
  color: #94a3b8;
}

.right-stack {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.mini-empty {
  padding: 20px;
  text-align: center;
  border-radius: 12px;
  background: #f8fafc;
  font-size: 13px;
  color: #64748b;
}

.doc-timeline {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.doc-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 12px;
  border-radius: 12px;
  background: #f8fafc;
  cursor: pointer;
  transition: background 0.16s ease;
}

.doc-row:hover {
  background: #eff6ff;
}

.doc-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  flex-shrink: 0;
}

.doc-dot.posted { background: #10b981; }
.doc-dot.draft { background: #f59e0b; }

.doc-main {
  flex: 1;
  min-width: 0;
}

.doc-no {
  font-size: 13.5px;
  font-weight: 700;
  color: #0f172a;
}

.doc-sub {
  font-size: 12px;
  color: #64748b;
  margin-top: 2px;
}

.doc-right {
  text-align: right;
}

.doc-amt {
  font-size: 14px;
  font-weight: 700;
  color: #0f172a;
}

.status-chip {
  display: inline-block;
  margin-top: 3px;
  font-size: 11px;
  font-weight: 600;
  padding: 1px 8px;
  border-radius: 999px;
}

.status-chip.posted {
  background: #dcfce7;
  color: #15803d;
}

.status-chip.draft {
  background: #fef3c7;
  color: #b45309;
}

.flow-steps {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.flow-step {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px;
  border-radius: 12px;
  background: #f8fafc;
  border: 1px solid #eef2f7;
}

.flow-step.done {
  background: #eff6ff;
  border-color: #bfdbfe;
  cursor: pointer;
}

.flow-step.next {
  background: #ecfdf5;
  border-color: #a7f3d0;
}

.step-badge {
  font-size: 11px;
  font-weight: 800;
  padding: 4px 8px;
  border-radius: 8px;
  background: #e2e8f0;
  color: #475569;
  flex-shrink: 0;
}

.flow-step.done .step-badge {
  background: #2563eb;
  color: #ffffff;
}

.flow-step.next .step-badge {
  background: #10b981;
  color: #ffffff;
}

.flow-step strong {
  display: block;
  font-size: 13px;
  color: #0f172a;
}

.flow-step span:last-child {
  display: block;
  font-size: 11.5px;
  color: #64748b;
  margin-top: 2px;
}

@media (max-width: 1180px) {
  .kpi-grid { grid-template-columns: repeat(2, 1fr); }
  .insight-grid { grid-template-columns: 1fr; }
  .welcome-banner { grid-template-columns: 1fr; }
  .banner-visual { display: none; }
}
</style>
