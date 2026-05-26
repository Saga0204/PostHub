<template>
  <div class="auth-page">
    <div class="auth-box">
      <div class="auth-form">
        <h3>注册</h3>
        <form @submit.prevent="handleRegister">
          <div class="form-group">
            <label class="form-label">用户名</label>
            <input v-model="form.username" class="input" placeholder="请输入用户名" required />
          </div>
          <div class="form-group">
            <label class="form-label">昵称（选填）</label>
            <input v-model="form.nickname" class="input" placeholder="给自己起个名字" />
          </div>
          <div class="form-group">
            <label class="form-label">密码</label>
            <input v-model="form.password" class="input" type="password" placeholder="至少6位密码" required />
          </div>
          <div class="form-group">
            <label class="form-label">确认密码</label>
            <input v-model="confirmPwd" class="input" type="password" placeholder="再次输入密码" required />
          </div>
          <button type="submit" class="btn btn-primary" style="width:100%;justify-content:center;height:46px;font-size:15px;" :disabled="loading">
            {{ loading ? '注册中...' : '注 册' }}
          </button>
        </form>
        <p class="switch">已有账号？<router-link to="/login">立即登录</router-link></p>
      </div>
      <div class="auth-visual">
        <div class="av-icon">✦</div>
        <h2>加入我们</h2>
        <p>创建账号，分享你的精彩内容</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { register } from '../api/user'
import { toast } from '../utils/toast'

const router = useRouter()
const loading = ref(false)
const form = reactive({ username: '', nickname: '', password: '' })
const confirmPwd = ref('')

function handleRegister() {
  if (!form.username || !form.password) { toast('请填写必填项', 'warning'); return }
  if (form.password.length < 6) { toast('密码至少6位', 'warning'); return }
  if (form.password !== confirmPwd.value) { toast('两次密码不一致', 'error'); return }
  loading.value = true
  register({ username: form.username, password: form.password, nickname: form.nickname || form.username })
    .then(() => { toast('注册成功，请登录'); router.push('/login') })
    .finally(() => loading.value = false)
}
</script>

<style scoped>
.auth-page { display: flex; justify-content: center; align-items: center; min-height: calc(100vh - 124px); }
.auth-box { display: flex; width: 740px; min-height: 500px; background: var(--bg3); border: 1px solid var(--border); border-radius: 16px; overflow: hidden; box-shadow: 0 20px 60px rgba(0,0,0,0.5); }

.auth-visual { flex: 0 0 320px; background: linear-gradient(135deg, #1a1a2e, #16213e, #0f3460); display: flex; flex-direction: column; align-items: center; justify-content: center; text-align: center; padding: 40px; position: relative; overflow: hidden; }
.auth-visual::after { content: ''; position: absolute; width: 250px; height: 250px; background: radial-gradient(circle, rgba(72,209,181,0.25), transparent 70%); border-radius: 50%; bottom: -60px; left: -60px; }
.av-icon { width: 60px; height: 60px; border-radius: 14px; background: linear-gradient(135deg, var(--green), #38b2ac); display: flex; align-items: center; justify-content: center; font-size: 22px; color: #fff; margin-bottom: 16px; box-shadow: 0 8px 30px rgba(72,209,181,0.4); position: relative; z-index: 1; }
.auth-visual h2 { font-size: 22px; color: #fff; margin-bottom: 8px; position: relative; z-index: 1; }
.auth-visual p { font-size: 14px; color: rgba(255,255,255,0.6); line-height: 1.6; position: relative; z-index: 1; }

.auth-form { flex: 1; padding: 40px; }
.auth-form h3 { font-size: 20px; font-weight: 700; margin-bottom: 24px; font-family: 'Space Grotesk', sans-serif; }
.switch { text-align: center; margin-top: 16px; font-size: 14px; color: var(--text3); }
</style>
