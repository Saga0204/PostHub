<template>
  <div class="uprofile">
    <div v-if="errorMsg" class="error-state card">
      <p>{{ errorMsg }}</p>
      <button class="btn btn-primary btn-sm" @click="loadAll" style="margin-top:12px">重试</button>
    </div>

    <template v-else-if="user">
      <button class="btn btn-ghost btn-sm back-btn" @click="$router.back()">← 返回</button>

      <div class="profile-head card">
        <div class="avatar avatar-lg" :style="user.avatar ? {} : { background: userColor }">
          <img v-if="user.avatar" :src="'/uploads/' + user.avatar" class="avatar-img" />
          <span v-else>{{ initial }}</span>
        </div>
        <div class="head-info">
          <h1>{{ user.nickname || user.username }}</h1>
          <p class="uname">@{{ user.username }}</p>
          <p class="sig">{{ user.signature || '这个人很懒，什么都没写~' }}</p>
        </div>
        <button v-if="auth.state.isLogin && String(auth.state.userId) !== String(uid)"
                :class="['btn btn-sm', isFollowing ? 'btn-outline' : 'btn-primary']"
                @click="toggleFollow">
          {{ isFollowing ? '已关注' : '+ 关注' }}
        </button>
      </div>

      <div class="tabs card">
        <button :class="['tab', { active: activeTab === 'posts' }]" @click="switchTab('posts')">
          {{ user.nickname || user.username }} 的帖子
        </button>
        <button :class="['tab', { active: activeTab === 'info' }]" @click="switchTab('info')">
          个人资料
        </button>
      </div>

      <div v-if="activeTab === 'posts'">
        <div v-if="postLoading" class="spinner"></div>
        <div v-else-if="posts.length === 0" class="empty">TA 还没有发布帖子</div>
        <div v-else class="v-grid">
          <div v-for="v in posts" :key="v.id" class="post-card card" @click="$router.push(`/post/${v.id}`)">
            <div class="v-cover"><img :src="coverUrl(v)" :alt="v.title" /><span v-if="imageCount(v) > 1" class="img-badge-sm">{{ imageCount(v) }}张</span></div>
            <div class="v-info"><h4>{{ v.title }}</h4><span>{{ fmt(v.viewCount) }} 浏览 · {{ v.createTime?.substring(0,10) }}</span></div>
          </div>
        </div>
      </div>

      <div v-if="activeTab === 'info'" class="info-grid">
        <div class="info-item card"><span class="ilabel">用户名</span><span>{{ user.username }}</span></div>
        <div class="info-item card"><span class="ilabel">昵称</span><span>{{ user.nickname || '-' }}</span></div>
        <div class="info-item card"><span class="ilabel">性别</span><span>{{ ['未知','男','女'][user.gender||0] }}</span></div>
        <div class="info-item card"><span class="ilabel">注册时间</span><span>{{ user.createTime?.substring(0,10) }}</span></div>
        <div class="info-item card"><span class="ilabel">签名</span><span>{{ user.signature || '-' }}</span></div>
      </div>

      <div v-if="auth.state.isLogin && String(auth.state.userId) !== String(uid)" class="side-section">
        <div v-if="mutualFollows.length > 0" class="card mutual-card">
          <h4>共同关注 <span class="badge">{{ mutualFollows.length }}</span></h4>
          <div class="mutual-list">
            <div v-for="m in mutualFollows" :key="m.id" class="mutual-item" @click="goUser(m.id)">
              <div class="avatar avatar-sm" :style="m.avatar ? {} : { background: authorColor(m.id) }">
                <img v-if="m.avatar" :src="'/uploads/' + m.avatar" class="avatar-img" />
                <span v-else>{{ (m.nickname||m.username||'?').charAt(0) }}</span>
              </div>
              <span class="mutual-name">{{ m.nickname || m.username }}</span>
            </div>
          </div>
        </div>
        <div v-if="suggestedUsers.length > 0" class="card suggest-card">
          <h4>可能认识的人</h4>
          <div class="suggest-grid">
            <div v-for="s in suggestedUsers" :key="s.id" class="suggest-card-item" @click="goUser(s.id)">
              <div class="avatar avatar-md" :style="s.avatar ? {} : { background: authorColor(s.id) }">
                <img v-if="s.avatar" :src="'/uploads/' + s.avatar" class="avatar-img" />
                <span v-else>{{ (s.nickname||s.username||'?').charAt(0) }}</span>
              </div>
              <span class="suggest-name">{{ s.nickname || s.username }}</span>
              <button v-if="!s.isFollowed" class="btn btn-primary btn-sm suggest-follow" @click.stop="followSuggested(s)">+ 关注</button>
              <span v-else class="suggest-followed">已关注</span>
            </div>
          </div>
        </div>
      </div>
    </template>

    <div v-else class="spinner"></div>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getUserInfo, follow, unfollow, getFollowStatus, getMutualFollows, getSuggestedUsers } from '../api/user'
import request from '../api/request'
import { useAuth } from '../store/auth'
import { toast } from '../utils/toast'
import { coverUrl, fmt, imageCount } from '../utils/post'

const route = useRoute()
const router = useRouter()
const auth = useAuth()

const uid = computed(() => route.params.userId)
const user = ref(null)
const posts = ref([])
const isFollowing = ref(false)
const activeTab = ref('posts')
const postLoading = ref(false)
const errorMsg = ref('')
const mutualFollows = ref([])
const suggestedUsers = ref([])

const initial = computed(() => (user.value?.nickname || user.value?.username || '?').charAt(0).toUpperCase())
const userColor = computed(() => {
  const c = ['#6c5ce7','#48d1b5','#ff6b6b','#fbbf24']
  return c[(user.value?.username||'').length % c.length]
})

function goUser(id) { router.push(`/user/${id}`) }

function loadAll() {
  errorMsg.value = ''
  user.value = null
  posts.value = []
  isFollowing.value = false
  mutualFollows.value = []
  suggestedUsers.value = []
  activeTab.value = 'posts'
  postLoading.value = false

  const id = uid.value
  if (!id) return

  getUserInfo(id)
    .then(res => { user.value = res.data; errorMsg.value = '' })
    .catch(() => { errorMsg.value = '加载用户信息失败，请稍后重试' })

  loadPosts()

  if (auth.state.isLogin) {
    getFollowStatus(id).then(res => { isFollowing.value = !!res.data }).catch(() => {})
    const myId = auth.state.userId
    if (String(myId) !== String(id)) {
      getMutualFollows(id).then(res => { mutualFollows.value = res.data || [] }).catch(() => {})
      getSuggestedUsers(6).then(res => { suggestedUsers.value = (res.data || []).map(u => ({...u, isFollowed: false})) }).catch(() => {})
    }
  }
}

function loadPosts() {
  postLoading.value = true
  request.get(`/content/user/${uid.value}`)
    .then(res => { posts.value = res.data || [] })
    .catch(() => {})
    .finally(() => { postLoading.value = false })
}

function switchTab(key) {
  activeTab.value = key
  if (key === 'posts' && posts.value.length === 0 && !postLoading.value) loadPosts()
}

function toggleFollow() {
  const id = uid.value
  if (isFollowing.value) {
    unfollow(id).then(() => { isFollowing.value = false; toast('已取消关注') })
  } else {
    follow(id).then(() => { isFollowing.value = true; toast('关注成功') })
  }
}

function followSuggested(u) {
  follow(u.id).then(() => { u.isFollowed = true; toast('关注成功') })
}

watch(uid, () => loadAll(), { immediate: true })

function authorColor(id) { const c = ['#6c5ce7','#48d1b5','#ff6b6b','#fbbf24']; return c[String(id||'').length % c.length] }
</script>

<style scoped>
.uprofile { max-width: 900px; margin: 0 auto; }
.error-state { padding: 48px 24px; text-align: center; color: var(--text2); }
.error-state p { font-size: 15px; margin-bottom: 8px; }

.back-btn { margin-bottom: 12px; }
.profile-head { display: flex; align-items: center; gap: 20px; padding: 24px 28px; margin-bottom: 16px; }
.head-info h1 { font-size: 22px; font-weight: 700; font-family: 'Space Grotesk', sans-serif; }
.uname { color: var(--text3); font-size: 14px; margin-top: 2px; }
.sig { color: var(--text2); font-size: 14px; margin-top: 4px; }

.tabs { display: flex; gap: 4px; padding: 6px; margin-bottom: 16px; }
.tab { padding: 10px 20px; border: none; background: transparent; color: var(--text2); font-size: 14px; border-radius: 8px; cursor: pointer; transition: all 0.2s; }
.tab:hover { background: var(--bg4); color: var(--text); }
.tab.active { background: var(--accent); color: #fff; }

.v-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; }
.post-card { cursor: pointer; overflow: hidden; transition: all 0.2s; }
.post-card:hover { border-color: var(--accent); transform: translateY(-2px); }
.v-cover { height: 120px; background: #1a1a2e; overflow: hidden; position: relative; }
.v-cover img { width: 100%; height: 100%; object-fit: cover; }
.img-badge-sm { position: absolute; top: 4px; left: 4px; background: rgba(108,92,231,0.85); color: #fff; font-size: 10px; padding: 1px 6px; border-radius: 8px; backdrop-filter: blur(4px); }
.v-info { padding: 10px 12px; }
.v-info h4 { font-size: 14px; font-weight: 500; margin-bottom: 4px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.v-info span { font-size: 12px; color: var(--text3); }

.info-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 12px; }
.info-item { padding: 16px 20px; display: flex; flex-direction: column; gap: 4px; }
.ilabel { font-size: 11px; color: var(--text3); text-transform: uppercase; letter-spacing: 0.5px; }
.info-item span:last-child { font-size: 15px; font-weight: 500; }

.side-section { margin-top: 20px; display: flex; flex-direction: column; gap: 16px; }
.mutual-card, .suggest-card { padding: 20px 24px; }
.mutual-card h4, .suggest-card h4 { font-size: 14px; font-weight: 600; margin-bottom: 12px; display: flex; align-items: center; gap: 6px; }
.badge { background: var(--accent); color: #fff; font-size: 11px; padding: 2px 8px; border-radius: 10px; }
.mutual-list { display: flex; flex-wrap: wrap; gap: 8px; }
.mutual-item { display: flex; align-items: center; gap: 6px; cursor: pointer; padding: 4px 8px; border-radius: 8px; transition: background 0.2s; }
.mutual-item:hover { background: var(--bg4); }
.mutual-name { font-size: 13px; color: var(--text2); }

/* Suggested users - horizontal cards */
.suggest-grid { display: flex; gap: 16px; flex-wrap: wrap; }
.suggest-card-item {
  display: flex; flex-direction: column; align-items: center; gap: 8px;
  padding: 16px 12px; border-radius: 12px; cursor: pointer;
  transition: all 0.2s; min-width: 80px; flex: 1;
}
.suggest-card-item:hover { background: var(--bg4); transform: translateY(-2px); }
.suggest-name {
  font-size: 13px; color: var(--text); font-weight: 500;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 80px; text-align: center;
}
.suggest-follow { margin-top: 2px; }
.suggest-followed { font-size: 11px; color: var(--text3); margin-top: 2px; }

.avatar-img {
  width: 100%; height: 100%; border-radius: 50%;
  object-fit: cover; display: block;
}
</style>
