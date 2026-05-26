<template>
  <div class="detail" v-if="!loading">
    <div class="detail-main">
      <div class="gallery card">
        <div v-if="postImages.length > 0" class="gallery-main" @mouseenter="pauseAuto" @mouseleave="resumeAuto">
          <img :src="galleryImages[activeImage]" :alt="post.title" class="gallery-img" />
          <button v-if="galleryImages.length > 1" class="gallery-prev" @click.stop="goPrev">&lsaquo;</button>
          <button v-if="galleryImages.length > 1" class="gallery-next" @click.stop="goNext">&rsaquo;</button>
          <button v-if="galleryImages.length > 1" class="gallery-autoplay" @click.stop="toggleAutoPlay" :title="isPlaying ? '暂停' : '播放'">
            {{ isPlaying ? '⏸' : '▶' }}
          </button>
          <div v-if="galleryImages.length > 1" class="gallery-dots">
            <span v-for="(img, i) in galleryImages" :key="i" :class="['dot', { active: i === activeImage }]" @click.stop="goTo(i)"></span>
          </div>
        </div>
        <div v-else class="no-image">
          <svg width="64" height="64" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" opacity="0.3"><rect x="3" y="3" width="18" height="18" rx="2" ry="2"/><circle cx="8.5" cy="8.5" r="1.5"/><polyline points="21 15 16 10 5 21"/></svg>
          <p>暂无图片</p>
        </div>
      </div>

      <div class="info card">
        <h1 class="title">{{ post.title }}</h1>
        <div class="meta-line">
          <span>浏览 {{ fmt(post.viewCount) }}</span>
          <span>·</span>
          <span>{{ dateStr(post.createTime) }}</span>
        </div>
        <div v-if="post.tags" class="tags-row">
          <span v-for="t in tagList" :key="t" class="tag-badge">{{ t }}</span>
        </div>
        <div class="author-row">
          <div class="author-info" @click="$router.push(`/user/${post.userId}`)">
            <div class="avatar avatar-sm" :style="post.authorAvatar ? {} : { background: authorColor(post.userId) }">
                <img v-if="post.authorAvatar" :src="'/uploads/' + post.authorAvatar" class="avatar-img" />
                <span v-else>{{ initial }}</span>
              </div>
            <div>
              <div class="au-name">{{ post.authorNickname || post.authorName || '用户' }}</div>
              <div class="au-username">@{{ post.authorName || 'user' }}</div>
            </div>
          </div>
          <button v-if="auth.state.isLogin && auth.state.userId != post.userId"
                  :class="['btn btn-sm', isFollowing ? 'btn-outline' : 'btn-primary']"
                  @click="toggleFollow">
            {{ isFollowing ? '已关注' : '+ 关注' }}
          </button>
          <button v-if="auth.state.isLogin"
                  :class="['btn btn-sm', inBookmark ? 'btn-primary' : 'btn-outline']"
                  style="margin-left:8px;"
                  @click="toggleBookmark">
            {{ inBookmark ? '取消稍后看' : '📌 稍后再看' }}
          </button>
        </div>
        <div class="action-row">
          <button :class="['btn act-btn', liked ? 'act-on' : 'btn-outline']" @click="handleLike" :disabled="!auth.state.isLogin">
            👍 点赞 <span class="act-num">{{ fmt(likeCount) }}</span>
          </button>
          <button :class="['btn act-btn', hasCoined ? 'act-on' : 'btn-outline']" @click="handleCoin" :disabled="!auth.state.isLogin">
            🪙 投币 <span class="act-num">{{ fmt(coinCount) }}</span>
          </button>
          <button :class="['btn act-btn', favorited ? 'act-on' : 'btn-outline']" @click="handleFavorite" :disabled="!auth.state.isLogin">
            ⭐ 收藏 <span class="act-num">{{ fmt(favoriteCount) }}</span>
          </button>
        </div>
        <div class="desc" v-if="post.content || post.description">{{ post.content || post.description }}</div>
      </div>

      <div class="comments card">
        <h3>评论 <span class="badge badge-accent">{{ comments.length }}</span></h3>
        <div v-if="auth.state.isLogin" class="comment-form">
          <textarea v-model="commentText" class="input textarea" placeholder="发一条友好的评论吧..." rows="3" maxlength="500"></textarea>
          <button class="btn btn-primary btn-sm" @click="sendComment" :disabled="sending">{{ sending ? '发送中...' : '发表评论' }}</button>
        </div>
        <div v-if="comments.length === 0" class="empty">暂无评论，快来抢沙发吧~</div>
        <div v-for="c in comments" :key="c.id" class="comment-item">
          <div class="c-avatar avatar avatar-sm" :style="c.avatar ? {} : { background: authorColor(c.userId) }" @click="$router.push(`/user/${c.userId}`)">
            <img v-if="c.avatar" :src="'/uploads/' + c.avatar" class="avatar-img" />
            <span v-else>{{ (c.username || '?').charAt(0) }}</span>
          </div>
          <div class="c-body">
            <div class="c-head">
              <span class="c-user" @click="$router.push(`/user/${c.userId}`)">{{ c.username || '用户'+c.userId }}</span>
              <span class="c-time">{{ c.createTime?.substring(0, 16) }}</span>
            </div>
            <p class="c-text">{{ c.content }}</p>
          </div>
        </div>
      </div>
    </div>
  </div>
  <div v-else class="spinner"></div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getPostDetail } from '../api/post'
import { toggleLike, addCoin, toggleFavorite, addComment, getComments, getInteractStatus } from '../api/interact'
import { follow, unfollow, getFollowStatus } from '../api/user'
import request from '../api/request'
import { useAuth } from '../store/auth'
import { toast } from '../utils/toast'
import { fmt } from '../utils/post'

const route = useRoute()
const auth = useAuth()
const postId = ref(route.params.id)
const loading = ref(true)
const post = ref({})
const comments = ref([])
const commentText = ref('')
const sending = ref(false)
const liked = ref(false)
const hasCoined = ref(false)
const favorited = ref(false)
const likeCount = ref(0)
const coinCount = ref(0)
const favoriteCount = ref(0)
const isFollowing = ref(false)
const inBookmark = ref(false)
const activeImage = ref(0)
const isPlaying = ref(true)
let autoTimer = null

const initial = computed(() => (post.value.authorNickname || post.value.authorName || '?').charAt(0).toUpperCase())

const postImages = computed(() => {
  if (Array.isArray(post.value.images)) return post.value.images
  if (typeof post.value.images === 'string') {
    try { return JSON.parse(post.value.images) } catch { return [] }
  }
  return []
})

const galleryImages = computed(() => postImages.value.map(img => imageUrl(img)))

const tagList = computed(() => {
  const t = post.value.tags
  if (!t) return []
  if (Array.isArray(t)) return t
  return String(t).split(',').map(s => s.trim()).filter(Boolean)
})

onMounted(() => {
  loadDetail()
  startAutoPlay()
})

onBeforeUnmount(() => { stopAutoPlay() })

watch(() => route.params.id, () => {
  stopAutoPlay()
  postId.value = route.params.id
  loading.value = true
  post.value = {}
  comments.value = []
  commentText.value = ''
  liked.value = false
  hasCoined.value = false
  favorited.value = false
  isFollowing.value = false
  inBookmark.value = false
  activeImage.value = 0
  isPlaying.value = true
  loadDetail()
})

function loadDetail() {
  const id = postId.value
  getPostDetail(id).then(res => {
    post.value = res.data
    likeCount.value = Number(res.data.likeCount) || 0
    coinCount.value = Number(res.data.coinCount) || 0
    favoriteCount.value = Number(res.data.favoriteCount) || 0
    recordReadHistory()
    if (auth.state.isLogin) {
      loadInteractStatus()
      loadFollowStatus()
      checkBookmark()
    }
  }).finally(() => {
    loading.value = false
    startAutoPlay()
  })
  loadComments()
}

function loadComments() {
  getComments(postId.value, { page: 1, size: 50 }).then(res => {
    comments.value = (res.data.records || []).map(c => ({
      ...c,
      username: c.username || ('用户' + c.userId)
    }))
  }).catch(() => {})
}

function loadInteractStatus() {
  getInteractStatus(postId.value).then(res => {
    liked.value = res.data.liked || false
    hasCoined.value = (res.data.coinAmount || 0) > 0
    favorited.value = res.data.favorited || false
    likeCount.value = res.data.likeCount != null ? Number(res.data.likeCount) : likeCount.value
    coinCount.value = res.data.coinCount != null ? Number(res.data.coinCount) : coinCount.value
    favoriteCount.value = res.data.favoriteCount != null ? Number(res.data.favoriteCount) : favoriteCount.value
  }).catch(() => {})
}

function loadFollowStatus() {
  if (post.value.userId) {
    getFollowStatus(post.value.userId).then(res => {
      isFollowing.value = res.data || false
    }).catch(() => {})
  }
}

function toggleFollow() {
  const uid = post.value.userId
  if (isFollowing.value) {
    unfollow(uid).then(() => { isFollowing.value = false; toast('已取消关注') })
  } else {
    follow(uid).then(() => { isFollowing.value = true; toast('关注成功') })
  }
}

function handleLike() {
  toggleLike(postId.value).then(res => {
    liked.value = res.data.liked
    likeCount.value = res.data.count != null ? Number(res.data.count) : likeCount.value
  }).catch(() => {})
}

function handleCoin() {
  addCoin(postId.value, 1).then(res => {
    hasCoined.value = true
    coinCount.value = res.data.count != null ? Number(res.data.count) : coinCount.value
    toast('投币成功')
  }).catch(() => {})
}

function handleFavorite() {
  toggleFavorite(postId.value).then(res => {
    favorited.value = res.data.favorited
    favoriteCount.value = res.data.count != null ? Number(res.data.count) : favoriteCount.value
  }).catch(() => {})
}

function sendComment() {
  if (!commentText.value.trim()) return
  sending.value = true
  addComment({ contentId: postId.value, content: commentText.value }).then(() => {
    toast('评论成功')
    commentText.value = ''
    loadComments()
  }).catch(() => {}).finally(() => sending.value = false)
}

function imageUrl(img) {
  if (!img) return ''
  if (typeof img === 'object' && img.url) img = img.url
  return String(img).startsWith('http') ? String(img) : `http://localhost:8082/uploads/${img}`
}

function goPrev() {
  if (activeImage.value > 0) { activeImage.value--; resetAutoPlay() }
}
function goNext() {
  if (activeImage.value < galleryImages.value.length - 1) { activeImage.value++; resetAutoPlay() }
  else { stopAutoPlay() }
}
function goTo(i) {
  activeImage.value = i
  resetAutoPlay()
}

// --- Auto-play ---
function startAutoPlay() {
  if (galleryImages.value.length <= 1) return
  stopAutoPlay()
  isPlaying.value = true
  autoTimer = setInterval(() => {
    if (activeImage.value < galleryImages.value.length - 1) {
      activeImage.value++
    } else {
      stopAutoPlay()
    }
  }, 5000)
}

function stopAutoPlay() {
  if (autoTimer) { clearInterval(autoTimer); autoTimer = null }
  isPlaying.value = false
}

function resetAutoPlay() {
  if (!isPlaying.value) return
  startAutoPlay()
}

function pauseAuto() {
  if (autoTimer) { clearInterval(autoTimer); autoTimer = null }
}

function resumeAuto() {
  if (isPlaying.value && !autoTimer && activeImage.value < galleryImages.value.length - 1) {
    startAutoPlay()
  }
}

function toggleAutoPlay() {
  if (isPlaying.value) {
    stopAutoPlay()
  } else {
    startAutoPlay()
  }
}
function dateStr(t) { return t ? t.substring(0,10) : '' }
function authorColor(id) {
  const colors = ['#6c5ce7','#48d1b5','#ff6b6b','#fbbf24','#7c6ef0','#38b2ac']
  return colors[String(id||'').length % colors.length]
}

function recordReadHistory() {
  if (auth.state.isLogin) {
    request.post(`/content/read-history/${postId.value}`).catch(() => {})
  }
}

function checkBookmark() {
  if (auth.state.isLogin) {
    request.get(`/content/bookmark/check/${postId.value}`).then(res => {
      inBookmark.value = res.data === true
    }).catch(() => {})
  }
}

function toggleBookmark() {
  if (inBookmark.value) {
    request.delete(`/content/bookmark/${postId.value}`).then(() => {
      inBookmark.value = false; toast('已取消稍后看')
    }).catch(() => {})
  } else {
    request.post(`/content/bookmark/${postId.value}`).then(() => {
      inBookmark.value = true; toast('已加入稍后再看')
    }).catch(() => {})
  }
}
</script>

<style scoped>
.detail { display: flex; gap: 24px; max-width: 1280px; margin: 0 auto; }
.detail-main { flex: 1; min-width: 0; }

.gallery { overflow: hidden; margin-bottom: 16px; }
.gallery-main { position: relative; background: #0a0a0f; }
.gallery-img { width: 100%; max-height: 560px; object-fit: contain; display: block; background: #0a0a0f; }
.no-image { padding: 80px 0; text-align: center; color: var(--text3); }
.no-image p { margin-top: 12px; }

.gallery-prev, .gallery-next {
  position: absolute; top: 50%; transform: translateY(-50%);
  width: 44px; height: 44px; border-radius: 50%;
  background: rgba(0,0,0,0.5); border: none; color: #fff;
  font-size: 28px; cursor: pointer; display: flex; align-items: center;
  justify-content: center; transition: all 0.25s; z-index: 2;
}
.gallery-prev { left: 12px; }
.gallery-next { right: 12px; }
.gallery-prev:hover, .gallery-next:hover { background: rgba(108,92,231,0.7); }

.gallery-autoplay {
  position: absolute; top: 12px; right: 12px;
  width: 36px; height: 36px; border-radius: 50%;
  background: rgba(0,0,0,0.5); border: none; color: #fff;
  font-size: 14px; cursor: pointer; display: flex; align-items: center;
  justify-content: center; transition: all 0.25s; z-index: 2;
}
.gallery-autoplay:hover { background: rgba(108,92,231,0.7); }

.gallery-dots {
  position: absolute; bottom: 14px; left: 50%; transform: translateX(-50%);
  display: flex; gap: 8px; z-index: 2;
}
.dot { width: 8px; height: 8px; border-radius: 50%; background: rgba(255,255,255,0.4); cursor: pointer; transition: all 0.2s; }
.dot.active { background: #fff; transform: scale(1.3); }

.info { padding: 20px 24px; margin-bottom: 16px; }
.title { font-size: 20px; font-weight: 700; font-family: 'Space Grotesk', sans-serif; margin-bottom: 8px; }
.meta-line { display: flex; gap: 8px; align-items: center; color: var(--text3); font-size: 13px; margin-bottom: 16px; }
.tags-row { display: flex; gap: 6px; flex-wrap: wrap; margin-bottom: 12px; }
.tag-badge { padding: 3px 10px; border-radius: 12px; background: rgba(108,92,231,0.15); color: var(--accent2); font-size: 12px; }

.author-row { display: flex; align-items: center; justify-content: space-between; padding: 12px 0; border-top: 1px solid var(--border); border-bottom: 1px solid var(--border); margin-bottom: 12px; }
.author-info { display: flex; align-items: center; gap: 10px; cursor: pointer; }
.author-info:hover .au-name { color: var(--accent2); }
.au-name { font-size: 14px; font-weight: 500; }
.au-username { font-size: 12px; color: var(--text3); }

.action-row { display: flex; gap: 10px; margin-bottom: 12px; }
.act-btn { gap: 4px; }
.act-on { background: rgba(108,92,231,0.15); border-color: var(--accent); color: var(--accent2); }
.act-btn:disabled { opacity: 0.5; cursor: not-allowed; }
.act-num { font-weight: 600; font-size: 12px; }

.desc { background: var(--bg2); border-radius: var(--radius-sm); padding: 14px 16px; color: var(--text2); font-size: 14px; line-height: 1.7; white-space: pre-wrap; }

.comments { padding: 20px 24px; }
.comments h3 { font-size: 16px; font-weight: 600; margin-bottom: 16px; display: flex; align-items: center; gap: 8px; }

.comment-form { margin-bottom: 20px; }
.comment-form textarea { margin-bottom: 8px; }

.comment-item { display: flex; gap: 12px; padding: 14px 0; border-bottom: 1px solid var(--border); }
.comment-item:last-child { border-bottom: none; }
.c-body { flex: 1; min-width: 0; }
.c-head { display: flex; justify-content: space-between; margin-bottom: 4px; }
.c-avatar { cursor: pointer; }
.c-user { font-size: 13px; font-weight: 500; cursor: pointer; }
.c-user:hover { color: var(--accent2); }
.c-time { font-size: 12px; color: var(--text3); }
.c-text { font-size: 14px; color: var(--text2); line-height: 1.6; word-break: break-all; }

.avatar-img {
  width: 100%; height: 100%; border-radius: 50%;
  object-fit: cover; display: block;
}
</style>
