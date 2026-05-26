<template>
  <div class="hot">
    <div class="page-head">
      <h1>🔥 热门榜单</h1>
      <p>全站最受欢迎的内容</p>
    </div>

    <div v-if="loading" class="spinner"></div>

    <div v-else class="hot-list">
      <div v-for="(v, idx) in posts" :key="v.id" class="hot-card card" @click="$router.push(`/post/${v.id}`)">
        <div :class="['rank', idx < 3 ? 'top'+(idx+1) : '']">{{ idx + 1 }}</div>
        <div class="hot-cover">
          <img :src="coverUrl(v)" :alt="v.title" />
          <span v-if="imageCount(v) > 1" class="img-badge">{{ imageCount(v) }}张</span>
        </div>
        <div class="hot-info">
          <h3>{{ v.title }}</h3>
          <div class="hot-author" @click.stop="$router.push(`/user/${v.userId}`)">
            <div class="avatar avatar-sm" :style="v.authorAvatar ? {} : { background: authorColor(v.userId) }">
            <img v-if="v.authorAvatar" :src="'/uploads/' + v.authorAvatar" class="avatar-img" />
            <span v-else>{{ (v.authorNickname || v.authorName || '?').charAt(0) }}</span>
          </div>
            <span>{{ v.authorNickname || v.authorName }}</span>
          </div>
          <div class="hot-stats">
            <span>浏览 {{ fmt(v.viewCount) }}</span>
            <span>👍 {{ fmt(v.likeCount) }}</span>
            <span>⭐ {{ fmt(v.favoriteCount) }}</span>
          </div>
        </div>
      </div>
    </div>

    <div v-if="!loading && posts.length === 0" class="empty">暂无热门内容</div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getHotPosts } from '../api/post'
import { coverUrl, fmt, imageCount } from '../utils/post'

const posts = ref([])
const loading = ref(false)

onMounted(() => {
  loading.value = true
  getHotPosts().then(res => { posts.value = res.data || [] }).finally(() => loading.value = false)
})

function authorColor(id) {
  const colors = ['#6c5ce7','#48d1b5','#ff6b6b','#fbbf24','#7c6ef0','#38b2ac']
  return colors[String(id||'').length % colors.length]
}
</script>

<style scoped>
.hot { max-width: 900px; margin: 0 auto; }
.page-head { text-align: center; margin-bottom: 32px; }
.page-head h1 { font-size: 28px; font-weight: 700; font-family: 'Space Grotesk', sans-serif; }
.page-head p { color: var(--text3); font-size: 14px; margin-top: 6px; }

.hot-list { display: flex; flex-direction: column; gap: 12px; }
.hot-card { display: flex; gap: 16px; align-items: center; cursor: pointer; padding: 14px 16px; transition: all 0.25s; position: relative; }
.hot-card:hover { border-color: var(--accent); transform: translateX(6px); box-shadow: 0 4px 24px rgba(108,92,231,0.15); }

.rank { width: 36px; height: 36px; border-radius: 8px; background: var(--bg4); color: var(--text2); display: flex; align-items: center; justify-content: center; font-weight: 700; font-size: 16px; flex-shrink: 0; font-family: 'Space Grotesk', sans-serif; }
.rank.top1 { background: linear-gradient(135deg, #fbbf24, #f59e0b); color: #000; }
.rank.top2 { background: linear-gradient(135deg, #94a3b8, #64748b); color: #fff; }
.rank.top3 { background: linear-gradient(135deg, #d97706, #b45309); color: #fff; }

.hot-cover { width: 200px; height: 120px; background: #1a1a2e; border-radius: 8px; overflow: hidden; flex-shrink: 0; position: relative; }
.img-badge { position: absolute; top: 6px; left: 6px; background: rgba(108,92,231,0.85); color: #fff; font-size: 10px; padding: 1px 6px; border-radius: 8px; backdrop-filter: blur(4px); }
.hot-cover img { width: 100%; height: 100%; object-fit: cover; }
.hot-info { flex: 1; min-width: 0; }
.hot-info h3 { font-size: 16px; font-weight: 600; margin-bottom: 6px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.hot-author { display: flex; align-items: center; gap: 6px; margin-bottom: 6px; }
.hot-author span { font-size: 12px; color: var(--text2); }
.hot-author span:hover { color: var(--accent2); }
.hot-stats { display: flex; gap: 16px; color: var(--text3); font-size: 13px; }
</style>
