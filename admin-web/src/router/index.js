import { createRouter, createWebHistory } from 'vue-router'
import Login from '../views/Login.vue'
import Layout from '../views/Layout.vue'
import Dashboard from '../views/Dashboard.vue'
import Spots from '../views/Spots.vue'
import Schedules from '../views/Schedules.vue'
import Bookings from '../views/Bookings.vue'
import UsersReviews from '../views/UsersReviews.vue'
import AuditLogs from '../views/AuditLogs.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: Login },
    {
      path: '/',
      component: Layout,
      redirect: '/dashboard',
      children: [
        { path: 'dashboard', component: Dashboard, meta: { title: '数据统计看板' } },
        { path: 'spots', component: Spots, meta: { title: '乡村景点管理' } },
        { path: 'schedules', component: Schedules, meta: { title: '分时段名额排班' } },
        { path: 'bookings', component: Bookings, meta: { title: '预约订单与核销' } },
        { path: 'others', component: UsersReviews, meta: { title: '用户与评价公告' } },
        { path: 'audit-logs', component: AuditLogs, meta: { title: '操作审计日志' } }
      ]
    }
  ]
})

router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('admin_token')
  if (to.path !== '/login' && !token) {
    next('/login')
  } else {
    next()
  }
})

export default router
