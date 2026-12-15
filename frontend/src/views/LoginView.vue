<template>
  <div class="login-page">
    <el-card class="login-card" shadow="always">
      <template #header>
        <div class="login-title">桐瑞进销存 SaaS（S0 步行骨架）</div>
      </template>
      <el-form :model="form" label-position="top" @submit.prevent="onSubmit">
        <el-form-item label="企业编码">
          <el-input v-model="form.tenantCode" placeholder="例如 XCTR 或 DEMO_B" />
        </el-form-item>
        <el-form-item label="登录账号">
          <el-input v-model="form.username" placeholder="例如 admin_a" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password placeholder="Admin@123" />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="loading" style="width: 100%">
          登录
        </el-button>
      </el-form>
      <div class="quick-demo">
        <span>S0 双租户演示快捷填充：</span>
        <el-button link type="primary" @click="fill('XCTR', 'admin_a')">租户 A（宣城桐瑞）</el-button>
        <el-button link type="warning" @click="fill('DEMO_B', 'admin_b')">租户 B（对照企业）</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const form = reactive({
  tenantCode: 'XCTR',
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
    await auth.login(form.tenantCode, form.username, form.password)
    ElMessage.success('登录成功')
    await router.push('/skus')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1d4ed8 0%, #0f172a 100%);
}
.login-card {
  width: 400px;
}
.login-title {
  font-size: 18px;
  font-weight: 600;
  text-align: center;
}
.quick-demo {
  margin-top: 14px;
  font-size: 12px;
  color: #64748b;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}
</style>
