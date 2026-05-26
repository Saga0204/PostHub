<template>
  <div class="search-page">
    <div class="search-header">
      <h2 v-if="keyword">"{{ keyword }}" 的搜索结果</h2>
      <h2 v-else>搜索内容</h2>
    </div>

    <div class="sort-bar">
      <button
        v-for="s in sorts"
        :key="s.key"
        :class="['sort-btn', { active: activeSort === s.key }]"
        @click="switchSort(s.key)"
      >{{ s.label }}</button>
    </div>

    <div v-if="loading" class="spinner"></div>

    <div v-else-if="posts.length === 0" class="empty">
      {{ keyword ? '没有找到相关内容' : '请输入关键词搜索' }}
    </div>

    <div v-else class="post-grid">
      <div v-for="post in posts" :key="post.id" class="post-card card" @click="$router.push(`/post/${post.id}`)">
        <div class="card-cover">
          <img :src="coverUrl(post)" :alt="post.title" />
          <div class="cover-hover"><span>浏览</span></div>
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

    <div class="pager" v-if="total > pageSize">
      <button :disabled="currentPage <= 1" @click="goPage(currentPage - 1)" class="btn btn-outline btn-sm">上一页</button>
      <span class="page-info">{{ currentPage }} / {{ Math.ceil(total / pageSize) }}</span>
      <button :disabled="currentPage >= Math.ceil(total / pageSize)" @click="goPage(currentPage + 1)" class="btn btn-outline btn-sm">下一页</button>
    </div>
  </div>
</template>

<script setup>
import { ref, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { searchPosts } from '../api/post'
import { coverUrl, fmt, imageCount } from '../utils/post'

const route = useRoute()
const router = useRouter()

const sorts = [
  { key: 'create_time', label: '最新发布' },
  { key: 'view_count', label: '最多浏览' },
  { key: 'like_count', label: '最多点赞' },
  { key: 'coin_count', label: '最多投币' },
  { key: 'favorite_count', label: '最多收藏' },
  { key: 'comment_count', label: '最多评论' }
]

const activeSort = ref('create_time')
const keyword = ref('')
const posts = ref([])
const loading = ref(false)
const currentPage = ref(1)
const pageSize = ref(12)
const total = ref(0)

onMounted(() => {
  keyword.value = route.query.q || ''
  activeSort.value = route.query.sort || 'create_time'
  if (keyword.value) loadResults()
})

watch(() => route.query.q, (newQ) => {
  keyword.value = newQ || ''
  currentPage.value = 1
  if (keyword.value) loadResults()
})

watch(() => route.query.sort, (newSort) => {
  activeSort.value = newSort || 'create_time'
  currentPage.value = 1
  if (keyword.value) loadResults()
})

function loadResults() {
  loading.value = true
  searchPosts({ keyword: keyword.value, page: currentPage.value, size: pageSize.value, sortBy: activeSort.value })
    .then(res => {
      const data = res.data
      posts.value = data.records || []
      total.value = data.total || 0
    })
    .catch(() => {
      posts.value = []
      total.value = 0
    })
    .finally(() => loading.value = false)
}

function switchSort(key) {
  activeSort.value = key
  currentPage.value = 1
  router.replace({ query: { q: keyword.value, sort: key } })
}

function goPage(p) {
  currentPage.value = p
  loadResults()
  window.scrollTo(0, 0)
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
.search-page { max-width: 1400px; margin: 0 auto; }

.search-header { margin-bottom: 24px; }
.search-header h2 { font-size: 22px; font-weight: 700; font-family: 'Space Grotesk', sans-serif; color: var(--text); }
.search-header h2 span { color: var(--accent2); }

.sort-bar { display: flex; gap: 8px; margin-bottom: 28px; flex-wrap: wrap; }
.sort-btn {
  padding: 8px 18px; border-radius: 20px; border: 1px solid var(--border);
  background: var(--bg2); color: var(--text2); font-size: 13px; cursor: pointer;
  transition: all 0.2s; user-select: none;
}
.sort-btn:hover { border-color: var(--accent); color: var(--accent2); }
.sort-btn.active { background: var(--accent); border-color: var(--accent); color: #fff; }

.post-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 20px; }
@media (max-width: 1200px) { .post-grid { grid-template-columns: repeat(3, 1fr); } }
@media (max-width: 860px)  { .post-grid { grid-template-columns: repeat(2, 1fr); } }

.post-card { cursor: pointer; overflow: hidden; transition: all 0.3s; }
.post-card:hover { transform: translateY(-6px); border-color: var(--accent); box-shadow: 0 12px 40px rgba(108,92,231,0.2); }

.card-cover { position: relative; height: 175px; background: #1a1a2e; overflow: hidden; }
.card-cover img { width: 100%; height: 100%; object-fit: cover; transition: transform 0.3s; }
.post-card:hover .card-cover img { transform: scale(1.05); }
.cover-hover { position: absolute; top:0; left:0; right:0; bottom:0; background: rgba(0,0,0,0.4); display: flex; align-items: center; justify-content: center; opacity: 0; transition: opacity 0.3s; }
.cover-hover span { width: 48px; height: 48px; border-radius: 50%; background: rgba(255,255,255,0.2); backdrop-filter: blur(4px); display: flex; align-items: center; justify-content: center; color: #fff; font-size: 18px; }
.post-card:hover .cover-hover { opacity: 1; }
.cover-stat { position: absolute; bottom: 8px; right: 8px; background: rgba(0,0,0,0.7); color: #ddd; font-size: 11px; padding: 3px 8px; border-radius: 4px; }
.img-badge { position: absolute; top: 8px; left: 8px; background: rgba(108,92,231,0.85); color: #fff; font-size: 11px; padding: 2px 8px; border-radius: 10px; backdrop-filter: blur(4px); }

.card-body { padding: 12px 14px; }
.card-title { font-size: 14px; font-weight: 500; margin-bottom: 8px; overflow: hidden; text-overflow: ellipsis; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; line-height: 1.4; }
.card-author { display: flex; align-items: center; gap: 6px; margin-bottom: 8px; }
.author-name { font-size: 12px; color: var(--text2); }
.author-name:hover { color: var(--accent2); }
.card-stats { display: flex; gap: 12px; font-size: 12px; color: var(--text3); }

.empty { text-align: center; color: var(--text3); padding: 80px 0; font-size: 15px; }

.spinner {
  width: 32px; height: 32px; margin: 40px auto; border: 3px solid var(--bg2);
  border-top-color: var(--accent); border-radius: 50%; animation: spin 0.7s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }

.pager { display: flex; align-items: center; justify-content: center; gap: 16px; margin-top: 32px; }
.page-info { color: var(--text2); font-size: 14px; }
</style>
