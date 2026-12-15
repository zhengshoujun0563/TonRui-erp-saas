<template>
  <el-container class="layout-root">
    <el-aside width="210px" class="layout-aside">
      <div class="brand">桐瑞进销存 SaaS</div>
      <el-menu
        :default-active="route.path"
        router
        background-color="#0f172a"
        text-color="#cbd5e1"
        active-text-color="#38bdf8"
      >
        <el-menu-item index="/skus">商品档案（Master）</el-menu-item>
        <el-menu-item index="/other-stock-ins">其他入库单（INV-02）</el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="layout-header">
        <div class="tenant-badge">
          <el-tag type="primary" effect="dark">{{ auth.user?.tenantName }}</el-tag>
          <span class="meta">账套 ID: {{ auth.user?.bookId }}</span>
        </div>
        <div class="user-actions">
          <span>{{ auth.user?.displayName }}</span>
          <el-button size="small" @click="onLogout">退出</el-button>
        </div>
      </el-header>
      <el-main class="layout-main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

async function onLogout() {
  await auth.logout()
  await router.push('/login')
}
</script>

<style scoped>
.layout-root {
  height: 100%;
}
.layout-aside {
  background-color: #0f172a;
  color: #fff;
}
.brand {
  height: 56px;
  line-height: 56px;
  text-align: center;
  font-size: 16px;
  font-weight: 700;
  border-bottom: 1px solid #1e293b;
}
.layout-header {
  background: #fff;
  border-bottom: 1px solid #e2e8f0;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.tenant-badge, .user-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}
.meta {
  font-size: 12px;
  color: #64748b;
}
.layout-main {
  padding: 16px;
}
</style>
