import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import LoginView from '../views/LoginView.vue'
import AppLayout from '../views/AppLayout.vue'
import SkuListView from '../views/SkuListView.vue'
import OtherStockInView from '../views/OtherStockInView.vue'

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', name: 'login', component: LoginView },
    {
      path: '/',
      component: AppLayout,
      redirect: '/skus',
      children: [
        { path: 'skus', name: 'skus', component: SkuListView },
        { path: 'other-stock-ins', name: 'other-stock-ins', component: OtherStockInView }
      ]
    }
  ]
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (!auth.initialized) {
    await auth.fetchMe()
  }
  if (to.path !== '/login' && !auth.user) {
    return '/login'
  }
  if (to.path === '/login' && auth.user) {
    return '/skus'
  }
  return true
})
