<template>
  <Teleport to="body">
    <div v-if="visible" class="drawer-overlay" @click.self="close">
      <div class="drawer-panel">
        <div class="drawer-head">
          <h3>📌 稍后再看</h3>
          <button class="drawer-close" @click="close">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18"/><path d="m6 6 12 12"/></svg>
          </button>
        </div>

        <div v-if="loading" class="spinner"></div>

        <div v-else-if="posts.length === 0" class="drawer-empty">
          <span class="empty-icon">📭</span>
          <p>还没有稍后再看的内容</p>
          <p class="empty-hint">在帖子详情页点击"稍后再看"添加</p>
        </div>

        <div v-else class="drawer-list">
          <div v-for="v in posts" :key="v.id" class="wl-item" @click="goPost(v.id)">
            <div class="wl-cover">
              <img :src="coverUrl(v)" :alt="v.title" />
              <span v-if="imageCount(v) > 1" class="img-badge-sm">{{ imageCount(v) }}张</span>
            </div>
            <div class="wl-info">
              <h4 class="wl-title">{{ v.title }}</h4>
              <span class="wl-author">{{ v.authorNickname || v.authorName || '用户' }}</span>
            </div>
            <button class="wl-remove" @click.stop="removeItem(v.id)" title="取消稍后看">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18"/><path d="m6 6 12 12"/></svg>
            </button>
          </div>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { getBookmarkList, removeBookmark } from '../api/post'
import { useAuth } from '../store/auth'
import { coverUrl, imageCount } from '../utils/post'

const props = defineProps({ visible: Boolean })
const emit = defineEmits(['close'])

const router = useRouter()
const auth = useAuth()
const posts = ref([])
const loading = ref(false)

watch(() => props.visible, (val) => {
  if (val && auth.state.isLogin) loadPosts()
})

function loadPosts() {
  loading.value = true
  getBookmarkList({ page: 1, size: 50 })
    .then(r => { posts.value = r.data?.records || [] })
    .catch(() => {})
    .finally(() => loading.value = false)
}

function removeItem(postId) {
  removeBookmark(postId).then(() => {
    posts.value = posts.value.filter(v => v.id !== postId)
  }).catch(() => {})
}

function goPost(id) {
  close()
  router.push(`/post/${id}`)
}

function close() {
  emit('close')
}
</script>

<style scoped>
.drawer-overlay {
  position: fixed; top: 0; left: 0; right: 0; bottom: 0;
  background: rgba(0,0,0,0.5); z-index: 300;
  display: flex; justify-content: flex-end;
}
.drawer-panel {
  width: 380px; max-width: 90vw; height: 100%;
  background: var(--bg2); border-left: 1px solid var(--border);
  display: flex; flex-direction: column;
  animation: slideIn 0.25s ease;
}
@keyframes slideIn { from { transform: translateX(20px); opacity: 0.8; } to { transform: translateX(0); opacity: 1; } }

.drawer-head {
  display: flex; align-items: center; justify-content: space-between;
  padding: 20px 24px; border-bottom: 1px solid var(--border); flex-shrink: 0;
}
.drawer-head h3 { font-size: 17px; font-weight: 700; font-family: 'Space Grotesk', sans-serif; }
.drawer-close { background: none; border: none; color: var(--text2); cursor: pointer; padding: 6px; border-radius: 8px; transition: all 0.2s; display: flex; }
.drawer-close:hover { background: var(--bg4); color: var(--text); }

.drawer-empty { flex: 1; display: flex; flex-direction: column; align-items: center; justify-content: center; padding: 32px; }
.empty-icon { font-size: 48px; margin-bottom: 12px; }
.drawer-empty p { color: var(--text2); font-size: 14px; }
.empty-hint { margin-top: 6px; font-size: 12px; color: var(--text3) !important; }

.drawer-list { flex: 1; overflow-y: auto; padding: 8px; }
.wl-item {
  display: flex; gap: 12px; padding: 12px; border-radius: var(--radius-sm);
  cursor: pointer; transition: all 0.2s; align-items: center;
}
.wl-item:hover { background: var(--bg4); }

.wl-cover { width: 120px; height: 68px; border-radius: 6px; overflow: hidden; flex-shrink: 0; position: relative; }
.img-badge-sm { position: absolute; top: 2px; left: 2px; background: rgba(108,92,231,0.85); color: #fff; font-size: 9px; padding: 1px 5px; border-radius: 6px; backdrop-filter: blur(4px); }
.wl-cover img { width: 100%; height: 100%; object-fit: cover; }

.wl-info { flex: 1; min-width: 0; }
.wl-title {
  font-size: 13px; font-weight: 500; margin-bottom: 4px;
  overflow: hidden; text-overflow: ellipsis; display: -webkit-box;
  -webkit-line-clamp: 2; -webkit-box-orient: vertical; line-height: 1.4;
}
.wl-author { font-size: 12px; color: var(--text3); }

.wl-remove {
  background: none; border: none; color: var(--text3); cursor: pointer;
  padding: 6px; border-radius: 50%; transition: all 0.2s; flex-shrink: 0;
  display: flex; align-items: center;
}
.wl-remove:hover { background: rgba(255,107,107,0.15); color: var(--red); }

.spinner {
  width: 28px; height: 28px; margin: 40px auto; border: 3px solid var(--bg2);
  border-top-color: var(--accent); border-radius: 50%; animation: spin 0.7s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
</style>
