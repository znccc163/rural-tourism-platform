<template>
  <div class="login-page">
    <!-- 左侧品牌视觉面板 -->
    <div class="brand-panel">
      <div class="brand-badge">
        <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M3 20h18L14 6l-4 7-3-4-4 11z" />
        </svg>
        <span>山野青岚 · 智慧乡游</span>
      </div>

      <div class="brand-hero">
        <h1>本地乡村旅游<br />分时预约运营中台</h1>
        <p>面向乡村采摘、古村农家乐、田园观光与生态露营场景的一体化轻量预约、限流防超卖与客流分析平台。</p>

        <div class="feature-grid">
          <div class="feat-pill"><span>01</span> Item-CF 个性化混合推荐</div>
          <div class="feat-pill"><span>02</span> InnoDB 原子扣减防超卖</div>
          <div class="feat-pill"><span>03</span> Haversine 地图距离导览</div>
          <div class="feat-pill"><span>04</span> Canvas 电子门票与核销</div>
        </div>
      </div>

      <div class="brand-foot">Spring Boot 2.7 · Vue 3 · MySQL 8.0 · WeChat Mini Program</div>
    </div>

    <!-- 右侧登录表单面板 -->
    <div class="form-panel">
      <div class="form-box">
        <div class="form-head">
          <h2>管理员登录</h2>
          <p>请输入管理员凭证进入乡村文旅运营中台</p>
        </div>

        <el-form :model="form" label-position="top" size="large" @submit.prevent="onLogin">
          <el-form-item label="管理员账号">
            <el-input v-model="form.username" placeholder="请输入管理员账号" />
          </el-form-item>
          <el-form-item label="登录密码">
            <el-input v-model="form.password" type="password" show-password placeholder="请输入密码" @keyup.enter="onLogin" />
          </el-form-item>

          <el-button
            type="primary"
            class="submit-btn"
            :loading="loading"
            @click="onLogin"
          >
            进入运营中台
          </el-button>
        </el-form>

        <div class="demo-bar">
          <span>演示管理员：<code>admin</code> / <code>123456</code></span>
          <el-button link type="primary" size="small" @click="fillDemo">一键填入</el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '../api/request'

const router = useRouter()
const loading = ref(false)
const form = reactive({ username: 'admin', password: '' })

function fillDemo() {
  form.username = 'admin'
  form.password = '123456'
}

async function onLogin() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  loading.value = true
  try {
    const res = await request.post('/api/auth/login', form)
    if (res.user.role !== 'ADMIN') {
      ElMessage.error('该账号不是管理员，无法进入管理后台')
      return
    }
    localStorage.setItem('admin_token', res.token)
    localStorage.setItem('admin_user', JSON.stringify(res.user))
    ElMessage.success('欢迎回来，' + res.user.nickname)
    router.push('/dashboard')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  background: #f4f7f5;
}
.brand-panel {
  flex: 1.15;
  background:
    radial-gradient(circle at 80% 20%, rgba(116, 198, 157, 0.25), transparent 45%),
    linear-gradient(155deg, #0d241b 0%, #1b4332 55%, #2d6a4f 100%);
  color: #ffffff;
  padding: 52px 64px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}
.brand-badge {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  background: rgba(255, 255, 255, 0.12);
  border: 1px solid rgba(255, 255, 255, 0.2);
  padding: 10px 18px;
  border-radius: 999px;
  font-size: 14px;
  font-weight: 600;
  width: fit-content;
}
.brand-hero h1 {
  font-size: 42px;
  line-height: 1.25;
  margin: 0 0 18px;
  letter-spacing: 0.5px;
}
.brand-hero p {
  font-size: 15px;
  line-height: 1.8;
  color: rgba(255, 255, 255, 0.8);
  max-width: 480px;
  margin: 0 0 36px;
}
.feature-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(190px, 240px));
  gap: 14px;
}
.feat-pill {
  background: rgba(255, 255, 255, 0.09);
  border: 1px solid rgba(255, 255, 255, 0.14);
  border-radius: 12px;
  padding: 12px 16px;
  font-size: 13px;
  display: flex;
  align-items: center;
  gap: 10px;
}
.feat-pill span {
  background: rgba(116, 198, 157, 0.3);
  color: #d8f3dc;
  font-weight: 700;
  font-size: 11px;
  padding: 3px 7px;
  border-radius: 6px;
}
.brand-foot {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.55);
  letter-spacing: 0.4px;
}
.form-panel {
  flex: 0.85;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px;
}
.form-box {
  width: 100%;
  max-width: 400px;
  background: #ffffff;
  border-radius: 22px;
  padding: 42px 38px;
  box-shadow: 0 18px 50px rgba(19, 42, 31, 0.08);
  border: 1px solid rgba(19, 42, 31, 0.06);
}
.form-head h2 {
  margin: 0 0 8px;
  font-size: 26px;
  color: #132a1f;
}
.form-head p {
  margin: 0 0 28px;
  font-size: 13px;
  color: #64748b;
}
.submit-btn {
  width: 100%;
  height: 46px;
  margin-top: 8px;
  font-size: 15px;
  font-weight: 600;
  background: linear-gradient(135deg, #1b4332 0%, #2d6a4f 100%);
  border: none;
}
.demo-bar {
  margin-top: 22px;
  padding: 12px 14px;
  border-radius: 12px;
  background: #f4f8f6;
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: #475569;
}
.demo-bar code {
  background: #e2efe8;
  color: #1b4332;
  padding: 2px 6px;
  border-radius: 5px;
  font-weight: 600;
}
@media (max-width: 900px) {
  .brand-panel { display: none; }
}
</style>
