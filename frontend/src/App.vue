<template>
  <div id="app">
    <header class="nav-header">
      <div class="nav-inner">
        <div class="nav-left">
          <router-link to="/" class="logo">
            <span class="logo-icon">✦</span>
            <span>PostHub</span>
          </router-link>
          <nav class="nav-links">
            <router-link to="/" class="nav-link" active-class="active">首页</router-link>
            <router-link to="/hot" class="nav-link" active-class="active">热门</router-link>
            <router-link v-if="auth.state.isLogin" to="/upload" class="nav-link" active-class="active">投稿</router-link>
          </nav>
        </div>
        <div class="nav-search">
          <div class="search-box">
            <input v-model="searchKeyword" class="search-input" placeholder="搜索内容..." @keyup.enter="doSearch" />
            <button class="search-btn" @click="doSearch">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><path d="m21 21-4.35-4.35"/></svg>
            </button>
          </div>
        </div>
        <div class="nav-right">
          <template v-if="auth.state.isLogin">
            <div class="notify-bell" @click="toggleNotify" v-click-outside="() => showNotify = false">
              <span class="bell-icon">🔔</span>
              <span v-if="unreadCount > 0" class="badge-dot"></span>
              <div class="dropdown dropdown-notify" v-if="showNotify">
                <div class="notify-head">
                  <strong>消息盒子</strong>
                  <button v-if="unreadCount > 0" class="btn-link" @click.stop="readAll">全部已读</button>
                </div>
                <div v-if="notifications.length === 0" class="notify-empty">暂无消息</div>
                <div v-for="n in notifications" :key="n.id"
                     :class="['notify-item', { unread: n.isRead === 0 }]"
                     @click="handleNotifyClick(n)">
                  <span class="ntype">{{ ['','👍','🪙','⭐','💬'][n.type] }}</span>
                  <div class="ncontent">
                    <p class="ntext">{{ n.content }}</p>
                    <span class="ntime">{{ n.createTime?.substring(0,16) }}</span>
                  </div>
                </div>
              </div>
            </div>
            <div class="user-menu" @click="showMenu = !showMenu" v-click-outside="() => showMenu = false">
              <div class="avatar avatar-sm" :style="auth.state.avatar ? {} : { background: userColor }">
                <img v-if="auth.state.avatar" :src="'/uploads/' + auth.state.avatar" class="avatar-img" />
                <span v-else>{{ initial }}</span>
              </div>
              <span class="user-name">{{ auth.state.nickname || auth.state.username }}</span>
              <div class="dropdown" v-if="showMenu">
                <router-link to="/profile" class="dropdown-item" @click="showMenu=false">个人中心</router-link>
                <button class="dropdown-item logout" @click="handleLogout">退出登录</button>
              </div>
            </div>
          </template>
          <template v-else>
            <router-link to="/login" class="btn btn-outline btn-sm">登录</router-link>
            <router-link to="/register" class="btn btn-primary btn-sm">注册</router-link>
          </template>
        </div>
      </div>
    </header>
    <main class="main-content">
      <router-view />
    </main>

    <button v-if="auth.state.isLogin" class="wl-fab" @click="showWL = true" title="稍后再看">
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m19 21-7-4-7 4V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v16z"/></svg>
    </button>

    <BookmarkDrawer :visible="showWL" @close="showWL = false" />
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useAuth } from './store/auth'
import { getNotifications, getUnreadCount, markRead, markAllRead } from './api/notification'
import BookmarkDrawer from './components/BookmarkDrawer.vue'

const router = useRouter()
const auth = useAuth()
const showMenu = ref(false)
const showNotify = ref(false)
const showWL = ref(false)
const notifications = ref([])
const unreadCount = ref(0)

const initial = computed(() => (auth.state.nickname || auth.state.username || '?').charAt(0).toUpperCase())
const searchKeyword = ref('')
const userColor = computed(() => {
  const colors = ['#6c5ce7', '#48d1b5', '#ff6b6b', '#fbbf24', '#7c6ef0', '#38b2ac']
  const idx = (auth.state.username || '').length % colors.length
  return colors[idx]
})

function handleLogout() {
  auth.setLogout()
  showMenu.value = false
  router.push('/login')
}

function doSearch() {
  const q = searchKeyword.value.trim()
  if (q) {
    router.push({ path: '/search', query: { q } })
    searchKeyword.value = ''
  }
}

function toggleNotify() {
  showNotify.value = !showNotify.value
  if (showNotify.value) {
    loadNotifications()
    loadUnreadCount()
  }
}

function loadNotifications() {
  getNotifications(1, 20).then(res => {
    notifications.value = res.data || []
  }).catch(() => {})
}

function loadUnreadCount() {
  getUnreadCount().then(res => {
    unreadCount.value = res.data?.count || 0
  }).catch(() => {})
}

function readAll() {
  markAllRead().then(() => {
    notifications.value.forEach(n => n.isRead = 1)
    unreadCount.value = 0
  })
}

function handleNotifyClick(n) {
  if (n.isRead === 0) {
    markRead(n.id).then(() => { n.isRead = 1; unreadCount.value = Math.max(0, unreadCount.value - 1) })
  }
  showNotify.value = false
  router.push(`/post/${n.videoId}`)
}

// Click outside directive
const vClickOutside = {
  mounted(el, binding) {
    el._clickOutside = (e) => { if (!el.contains(e.target)) binding.value(e) }
    document.addEventListener('click', el._clickOutside)
  },
  unmounted(el) {
    document.removeEventListener('click', el._clickOutside)
  }
}

onMounted(() => {
  showMenu.value = false
  if (auth.state.isLogin) loadUnreadCount()
})

// 登录后自动拉取未读通知数
watch(() => auth.state.isLogin, (val) => {
  if (val) loadUnreadCount()
  else unreadCount.value = 0
})

// 每 60 秒轮询未读数
const pollTimer = setInterval(() => {
  if (auth.state.isLogin) loadUnreadCount()
}, 60000)

onUnmounted(() => { clearInterval(pollTimer) })
</script>

<style scoped>
.nav-header {
  position: fixed; top: 0; width: 100%; z-index: 100;
  height: 64px; background: rgba(10,10,15,0.85);
  backdrop-filter: blur(20px); -webkit-backdrop-filter: blur(20px);
  border-bottom: 1px solid var(--border);
}
.nav-inner {
  max-width: 1400px; margin: 0 auto; height: 100%;
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 32px;
}
.nav-left { display: flex; align-items: center; gap: 40px; }
.nav-search { flex: 1; display: flex; justify-content: center; padding: 0 24px; }
.search-box { position: relative; width: 100%; max-width: 420px; }
.search-input { width: 100%; padding: 10px 44px 10px 18px; background: var(--bg3); border: 1px solid var(--border); border-radius: 24px; color: var(--text); font-size: 14px; outline: none; transition: all 0.2s; }
.search-input::placeholder { color: var(--text3); }
.search-input:focus { border-color: var(--accent); box-shadow: 0 0 0 3px rgba(108,92,231,0.15); }
.search-btn { position: absolute; right: 6px; top: 50%; transform: translateY(-50%); background: none; border: none; color: var(--text2); cursor: pointer; padding: 6px 10px; border-radius: 50%; transition: all 0.2s; display: flex; align-items: center; }
.search-btn:hover { color: var(--accent2); background: var(--bg4); }
.nav-right { display: flex; align-items: center; gap: 12px; }

.logo { display: flex; align-items: center; gap: 10px; text-decoration: none; color: var(--text); font-family: 'Space Grotesk', sans-serif; font-weight: 700; font-size: 20px; }
.logo:hover { text-decoration: none; }
.logo-icon { background: linear-gradient(135deg, var(--accent), var(--accent2)); width: 34px; height: 34px; border-radius: 8px; display: flex; align-items: center; justify-content: center; font-size: 14px; color: #fff; box-shadow: 0 4px 15px rgba(108,92,231,0.4); }

.nav-links { display: flex; gap: 4px; }
.nav-link { text-decoration: none; color: var(--text2); font-size: 14px; font-weight: 500; padding: 8px 16px; border-radius: 8px; transition: all 0.2s; }
.nav-link:hover { color: var(--text); background: var(--bg4); text-decoration: none; }
.nav-link.active { color: var(--accent2); background: rgba(108,92,231,0.1); }

.user-menu { position: relative; display: flex; align-items: center; gap: 8px; cursor: pointer; padding: 6px 14px; border-radius: 20px; background: var(--bg3); border: 1px solid var(--border); transition: all 0.2s; }
.user-menu:hover { border-color: var(--accent); }
.user-name { font-size: 14px; color: var(--text); }

.dropdown { position: absolute; top: 100%; right: 0; margin-top: 8px; background: var(--bg3); border: 1px solid var(--border); border-radius: var(--radius); min-width: 140px; overflow: hidden; box-shadow: var(--shadow); z-index: 200; }
.dropdown-item { display: block; width: 100%; padding: 12px 16px; border: none; background: transparent; color: var(--text); font-size: 14px; text-align: left; cursor: pointer; transition: background 0.2s; text-decoration: none; }
.dropdown-item:hover { background: var(--bg4); text-decoration: none; }
.dropdown-item.logout { color: var(--red); border-top: 1px solid var(--border); }

.main-content { margin-top: 64px; min-height: calc(100vh - 64px); padding: 32px; position: relative; z-index: 1; max-width: 1400px; margin-left: auto; margin-right: auto; }

.notify-bell { position: relative; cursor: pointer; padding: 8px 10px; border-radius: 8px; transition: background 0.2s; }
.notify-bell:hover { background: var(--bg4); }
.bell-icon { font-size: 20px; }
.badge-dot { position: absolute; top: 6px; right: 8px; width: 8px; height: 8px; background: var(--red); border-radius: 50%; border: 1.5px solid var(--bg3); }

.dropdown-notify { width: 380px; max-height: 480px; overflow-y: auto; }
.notify-head { display: flex; justify-content: space-between; align-items: center; padding: 14px 16px; border-bottom: 1px solid var(--border); font-size: 14px; }
.btn-link { background: none; border: none; color: var(--accent2); font-size: 13px; cursor: pointer; }
.btn-link:hover { text-decoration: underline; }
.notify-empty { padding: 32px 16px; text-align: center; color: var(--text3); font-size: 14px; }

.notify-item { display: flex; gap: 12px; padding: 14px 16px; border-bottom: 1px solid var(--border); cursor: pointer; transition: background 0.2s; }
.notify-item:hover { background: var(--bg4); }
.notify-item.unread { background: rgba(108,92,231,0.05); }
.ntype { font-size: 18px; flex-shrink: 0; }
.ncontent { flex: 1; min-width: 0; }
.ntext { font-size: 14px; color: var(--text); margin-bottom: 4px; line-height: 1.5; }
.ntime { font-size: 12px; color: var(--text3); }

.wl-fab {
  position: fixed; bottom: 32px; right: 32px; z-index: 200;
  width: 52px; height: 52px; border-radius: 50%;
  background: var(--accent); border: none; color: #fff; cursor: pointer;
  display: flex; align-items: center; justify-content: center;
  box-shadow: 0 6px 24px rgba(108,92,231,0.4);
  transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
}
.wl-fab:hover { transform: scale(1.08); box-shadow: 0 8px 32px rgba(108,92,231,0.55); }
</style>
