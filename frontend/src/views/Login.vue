<template>
  <div class="auth-page">
    <div class="auth-box">
      <div class="auth-visual">
        <div class="av-icon">▶</div>
        <h2>欢迎回来</h2>
        <p>登录 PostHub，继续探索精彩内容</p>
      </div>
      <div class="auth-form">
        <h3>登录</h3>
        <form @submit.prevent="handleLogin">
          <div class="form-group">
            <label class="form-label">用户名</label>
            <input v-model="form.username" class="input" placeholder="请输入用户名" required />
          </div>
          <div class="form-group">
            <label class="form-label">密码</label>
            <input v-model="form.password" class="input" type="password" placeholder="请输入密码" required @keyup.enter="handleLogin" />
          </div>
          <button type="submit" class="btn btn-primary" style="width:100%;justify-content:center;height:46px;font-size:15px;" :disabled="loading">
            {{ loading ? '登录中...' : '登 录' }}
          </button>
        </form>
        <p class="switch">还没有账号？<router-link to="/register">立即注册</router-link></p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { login } from '../api/user'
import { useAuth } from '../store/auth'
import { toast } from '../utils/toast'

const router = useRouter()
const auth = useAuth()
const loading = ref(false)
const form = reactive({ username: '', password: '' })

function handleLogin() {
  if (!form.username || !form.password) { toast('请填写用户名和密码', 'warning'); return }
  loading.value = true
  login(form).then(res => {
    const d = res.data
    auth.setLogin(d.token, { username: d.username, nickname: d.nickname, userId: d.userId, avatar: d.avatar })
    toast('登录成功')
    router.push('/')
  }).finally(() => loading.value = false)
}
</script>

<style scoped>
.auth-page { display: flex; justify-content: center; align-items: center; min-height: calc(100vh - 124px); }
.auth-box { display: flex; width: 740px; min-height: 440px; background: var(--bg3); border: 1px solid var(--border); border-radius: 16px; overflow: hidden; box-shadow: 0 20px 60px rgba(0,0,0,0.5); }

.auth-visual { flex: 0 0 320px; background: linear-gradient(135deg, #1a1a2e, #16213e, #0f3460); display: flex; flex-direction: column; align-items: center; justify-content: center; text-align: center; padding: 40px; position: relative; overflow: hidden; }
.auth-visual::after { content: ''; position: absolute; width: 250px; height: 250px; background: radial-gradient(circle, rgba(108,92,231,0.25), transparent 70%); border-radius: 50%; top: -60px; right: -60px; }
.av-icon { width: 60px; height: 60px; border-radius: 14px; background: linear-gradient(135deg, var(--accent), var(--accent2)); display: flex; align-items: center; justify-content: center; font-size: 22px; color: #fff; margin-bottom: 16px; box-shadow: 0 8px 30px rgba(108,92,231,0.5); position: relative; z-index: 1; }
.auth-visual h2 { font-size: 22px; color: #fff; margin-bottom: 8px; position: relative; z-index: 1; }
.auth-visual p { font-size: 14px; color: rgba(255,255,255,0.6); line-height: 1.6; position: relative; z-index: 1; }

.auth-form { flex: 1; padding: 40px; }
.auth-form h3 { font-size: 20px; font-weight: 700; margin-bottom: 28px; font-family: 'Space Grotesk', sans-serif; }
.switch { text-align: center; margin-top: 16px; font-size: 14px; color: var(--text3); }
</style>
