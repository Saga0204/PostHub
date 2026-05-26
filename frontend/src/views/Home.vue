<template>
  <div class="home">
    <!-- Primary tabs: 推荐 | 关注 -->
    <div class="primary-tabs">
      <button
        v-for="tab in subTabs"
        :key="tab.key"
        :class="['primary-tab', { active: activeSubTab === tab.key }]"
        @click="selectSubTab(tab.key)"
      >
        <span class="tab-icon">{{ tab.icon }}</span>
        <span class="tab-label">{{ tab.label }}</span>
      </button>
    </div>

    <!-- Category tabs (only when 推荐 is selected) -->
    <div v-show="activeSubTab === 'recommend'" class="category-tabs">
      <span
        v-for="cat in categories"
        :key="cat.id || 'all'"
        :class="['category-tab', { active: activeCategory === (cat.id || 'all') }]"
        @click="selectCategory(cat.id || 'all')"
      >
        <span class="cat-icon">{{ catIcons[cat.id] || '📂' }}</span>
        {{ cat.name }}
      </span>
    </div>

    <!-- Loading spinner -->
    <div v-if="loading" class="spinner"></div>

    <!-- Empty state -->
    <div v-else-if="posts.length === 0" class="empty">
      <template v-if="activeSubTab === 'following' && !auth.state.isLogin">登录后查看关注动态</template>
      <template v-else>暂无内容</template>
    </div>

    <!-- Post grid -->
    <div v-else class="post-grid">
      <div v-for="post in posts" :key="post.id" class="post-card card" @click="$router.push(`/post/${post.id}`)">
        <div class="card-cover">
          <img v-if="coverUrl(post)" :src="coverUrl(post)" :alt="post.title" />
          <div v-else class="cover-placeholder">
            <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" opacity="0.3"><rect x="3" y="3" width="18" height="18" rx="2" ry="2"/><circle cx="8.5" cy="8.5" r="1.5"/><polyline points="21 15 16 10 5 21"/></svg>
          </div>
          <div v-if="coverUrl(post)" class="cover-hover"><span>浏览</span></div>
          <span v-if="imageCount(post) > 1" class="img-badge">{{ imageCount(post) }}张</span>
        <span class="cover-stat">浏览 {{ fmt(post.viewCount) }}</span>
        </div>
        <div class="card-body">
          <h3 class="card-title">{{ post.title }}</h3>
          <div class="card-author" @click.stop="$router.push(`/user/${post.userId}`)">
            <div class="avatar avatar-sm" :style="post.authorAvatar ? {} : { background: authorColor(post.userId) }">
                <img v-if="post.authorAvatar" :src="'/uploads/' + post.authorAvatar" class="avatar-img" />
                <span v-else>{{ (post.authorNickname || post.authorName || '?').charAt(0) }}</span>
              </div>
            <span class="author-name">{{ post.authorNickname || post.authorName || '用户' }}</span>
          </div>
          <div class="card-stats">
            <span>👍 {{ fmt(post.likeCount) }}</span>
            <span>💬 {{ fmt(post.commentCount) }}</span>
            <span>{{ dateStr(post.createTime) }}</span>
          </div>
        </div>
      </div>
    </div>

    <!-- Pagination -->
    <div class="pager" v-if="total > pageSize">
      <button :disabled="currentPage <= 1" @click="goPage(currentPage - 1)" class="btn btn-outline btn-sm">上一页</button>
      <span class="page-info">{{ currentPage }} / {{ Math.ceil(total / pageSize) }}</span>
      <button :disabled="currentPage >= Math.ceil(total / pageSize)" @click="goPage(currentPage + 1)" class="btn btn-outline btn-sm">下一页</button>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getHotPosts, getCategories, getCategoryPosts, getRecommendPosts, getFollowingPosts } from '../api/post'
import { useAuth } from '../store/auth'
import { coverUrl, fmt, imageCount } from '../utils/post'

const auth = useAuth()

// --- State ---
const posts = ref([])
const loading = ref(false)
const currentPage = ref(1)
const pageSize = ref(12)
const total = ref(0)

const categories = ref([{ id: null, name: '全部分区' }])
const activeCategory = ref('all')

const subTabs = [
  { key: 'recommend', label: '推荐', icon: '✨' },
  { key: 'following', label: '关注', icon: '👥' }
]
const activeSubTab = ref('recommend')

// --- Lifecycle ---
onMounted(() => {
  fetchCategories()
  loadPosts()
})

// --- Fetch categories ---
const iconPool = ['🎮','🎵','🎬','🏀','📱','🎨','📚','🔬','🌍','🍔','✈️','🐱','💻','🎸','📸','🏠']

function fetchCategories() {
  getCategories().then(res => {
    if (res.data && Array.isArray(res.data)) {
      const icons = {}
      res.data.forEach((c, i) => { icons[c.id] = iconPool[i % iconPool.length] })
      icons[null] = '🏠'
      catIcons.value = icons
      categories.value = [{ id: null, name: '全部分区' }, ...res.data]
    }
  }).catch(() => {})
}

// --- Main load dispatcher ---
function loadPosts() {
  loading.value = true
  const page = currentPage.value
  const size = pageSize.value

  let promise
  if (activeCategory.value !== 'all') {
    promise = getCategoryPosts(activeCategory.value, { page, size })
  } else if (activeSubTab.value === 'recommend') {
    promise = loadRecommend()
  } else if (activeSubTab.value === 'following') {
    promise = loadFollowing()
  } else {
    promise = loadRecommend()
  }

  promise.then(res => {
    const data = res.data
    if (Array.isArray(data)) {
      total.value = data.length
      posts.value = data.slice((currentPage.value - 1) * pageSize.value, currentPage.value * pageSize.value)
    } else {
      posts.value = data.records || []
      total.value = data.total || 0
    }
  }).catch(() => {
    posts.value = []
    total.value = 0
  }).finally(() => {
    loading.value = false
  })
}

// --- Recommend: personalized when logged in, fallback to hot ---
function loadRecommend() {
  if (!auth.state.isLogin) {
    return getHotPosts()
  }
  return getRecommendPosts({ page: currentPage.value, size: pageSize.value }).catch(() => {
    return getHotPosts()
  })
}

// --- Following: auth-required ---
function loadFollowing() {
  if (!auth.state.isLogin) {
    return Promise.reject(new Error('未登录'))
  }
  return getFollowingPosts({ page: currentPage.value, size: pageSize.value })
}

// --- Events ---
const catIcons = ref({})

function goPage(p) {
  currentPage.value = p
  loadPosts()
  window.scrollTo(0, 0)
}

function selectCategory(id) {
  activeCategory.value = id || 'all'
  currentPage.value = 1
  loadPosts()
}

function selectSubTab(key) {
  activeSubTab.value = key
  currentPage.value = 1
  loadPosts()
}

function dateStr(t) {
  return t ? t.substring(0, 10) : ''
}
function authorColor(id) {
  const colors = ['#6c5ce7', '#48d1b5', '#ff6b6b', '#fbbf24', '#7c6ef0', '#38b2ac']
  return colors[String(id || '').length % colors.length]
}
</script>

<style scoped>
.home { max-width: 1400px; margin: 0 auto; }

/* ---- Primary tabs ---- */
.primary-tabs {
  display: flex; gap: 16px; justify-content: center; margin-bottom: 24px;
}
.primary-tab {
  display: flex; align-items: center; gap: 10px;
  padding: 14px 32px; border-radius: 16px; border: 2px solid transparent;
  background: var(--bg2); color: var(--text2); font-size: 16px; font-weight: 600;
  cursor: pointer; transition: all 0.3s cubic-bezier(0.4, 0, 0.2, 1);
  font-family: 'Space Grotesk', sans-serif; user-select: none;
}
.primary-tab:hover { border-color: var(--border); transform: translateY(-2px); }
.primary-tab.active {
  background: linear-gradient(135deg, rgba(108,92,231,0.25), rgba(167,139,250,0.15));
  border-color: var(--accent); color: var(--accent2);
  box-shadow: 0 6px 24px rgba(108,92,231,0.3); transform: translateY(-3px);
}
.tab-icon { font-size: 22px; }
.tab-label { font-size: 16px; letter-spacing: 1px; }

/* ---- Category tabs ---- */
.category-tabs {
  display: flex; flex-wrap: wrap; gap: 10px; justify-content: center; margin-bottom: 28px;
}
.category-tab {
  display: flex; align-items: center; gap: 6px;
  padding: 10px 20px; border-radius: 24px; font-size: 14px; font-weight: 500; cursor: pointer;
  color: var(--text2); background: var(--bg2); border: 1px solid transparent;
  transition: all 0.3s cubic-bezier(0.4, 0, 0.2, 1); user-select: none;
}
.cat-icon { font-size: 16px; }
.category-tab:hover { color: var(--accent2); border-color: var(--border); transform: translateY(-1px); }
.category-tab.active {
  background: linear-gradient(135deg, rgba(108,92,231,0.2), rgba(167,139,250,0.15));
  border-color: var(--accent); color: var(--accent2);
  box-shadow: 0 4px 12px rgba(108,92,231,0.25); transform: scale(1.05);
}

/* ---- Sub-tabs ---- */
.sub-tabs {
  display: flex; gap: 32px; justify-content: center; margin-bottom: 32px;
}
.sub-tab {
  font-size: 16px; cursor: pointer; color: var(--text2); padding-bottom: 8px;
  border-bottom: 2px solid transparent; transition: all 0.25s; user-select: none; font-weight: 500;
}
.sub-tab:hover { color: var(--accent2); }
.sub-tab.active { color: var(--accent); border-bottom-color: var(--accent); font-weight: 600; }

/* ---- Empty state ---- */
.empty { text-align: center; color: var(--text3); padding: 60px 0; font-size: 14px; }

/* ---- Post grid ---- */
.post-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 20px; }
@media (max-width: 1200px) { .post-grid { grid-template-columns: repeat(3, 1fr); } }
@media (max-width: 860px)  { .post-grid { grid-template-columns: repeat(2, 1fr); } }

.post-card { cursor: pointer; overflow: hidden; transition: all 0.3s; padding: 0; }
.post-card:hover { transform: translateY(-6px); border-color: var(--accent); box-shadow: 0 12px 40px rgba(108,92,231,0.2); }

.card-cover { position: relative; height: 175px; background: #1a1a2e; overflow: hidden; }
.card-cover img { width: 100%; height: 100%; object-fit: cover; transition: transform 0.3s; }
.post-card:hover .card-cover img { transform: scale(1.05); }
.cover-placeholder {
  width: 100%; height: 100%; display: flex; align-items: center; justify-content: center;
  color: var(--text3); background: var(--bg3);
}
.cover-hover { position: absolute; top:0; left:0; right:0; bottom:0; background: rgba(0,0,0,0.4); display: flex; align-items: center; justify-content: center; opacity: 0; transition: opacity 0.3s; }
.cover-hover span { width: 48px; height: 48px; border-radius: 50%; background: rgba(255,255,255,0.2); backdrop-filter: blur(4px); display: flex; align-items: center; justify-content: center; color: #fff; font-size: 18px; }
.post-card:hover .cover-hover { opacity: 1; }
.cover-stat { position: absolute; bottom: 8px; right: 8px; background: rgba(0,0,0,0.7); color: #ddd; font-size: 11px; padding: 3px 8px; border-radius: 4px; }
.img-badge { position: absolute; top: 8px; left: 8px; background: rgba(108,92,231,0.85); color: #fff; font-size: 11px; padding: 2px 8px; border-radius: 10px; backdrop-filter: blur(4px); }

.card-body { padding: 12px 14px; }
.card-title { font-size: 14px; font-weight: 500; margin-bottom: 8px; overflow: hidden; text-overflow: ellipsis; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; line-height: 1.4; }
.card-author { display: flex; align-items: center; gap: 6px; margin-bottom: 8px; cursor: pointer; }
.author-name { font-size: 12px; color: var(--text2); }
.author-name:hover { color: var(--accent2); }
.card-stats { display: flex; gap: 12px; font-size: 12px; color: var(--text3); }

/* ---- Spinner ---- */
.spinner {
  width: 32px; height: 32px; margin: 40px auto; border: 3px solid var(--bg2);
  border-top-color: var(--accent); border-radius: 50%; animation: spin 0.7s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }

/* ---- Pagination ---- */
.pager { display: flex; align-items: center; justify-content: center; gap: 16px; margin-top: 32px; }
.page-info { color: var(--text2); font-size: 14px; }
</style>
