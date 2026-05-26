<template>
  <div class="profile" v-if="user">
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
      <button class="btn btn-outline btn-sm edit-btn" @click="showEdit = !showEdit">编辑资料</button>
    </div>

    <div v-if="showEdit" class="edit-panel card">
      <h4>编辑个人资料</h4>
        <div class="avatar-upload" @click="$refs.avatarInput.click()">
          <div class="avatar avatar-lg avatar-upload-preview" :style="avatarPreview ? {} : { background: userColor }">
            <img v-if="avatarPreview" :src="avatarPreview" class="avatar-img" />
            <span v-else>{{ initial }}</span>
          </div>
          <div class="avatar-upload-text">
            <span class="avatar-upload-label">点击更换头像</span>
            <span v-if="uploading" class="avatar-upload-hint">上传中...</span>
          </div>
          <input ref="avatarInput" type="file" accept="image/*" class="avatar-file-input" @change="handleAvatarChange" />
        </div>
      <form @submit.prevent="saveProfile">
        <div class="form-group"><label class="form-label">昵称</label><input v-model="editForm.nickname" class="input" maxlength="30" /></div>
        <div class="form-group"><label class="form-label">邮箱</label><input v-model="editForm.email" class="input" /></div>
        <div class="form-group"><label class="form-label">手机号</label><input v-model="editForm.phone" class="input" /></div>
        <div class="form-group">
          <label class="form-label">性别</label>
          <div class="radio-group">
            <label v-for="(label, val) in {0:'未知',1:'男',2:'女'}" :key="val" class="radio">
              <input type="radio" :value="Number(val)" v-model.number="editForm.gender" /> {{ label }}
            </label>
          </div>
        </div>
        <div class="form-group"><label class="form-label">签名</label><textarea v-model="editForm.signature" class="input textarea" rows="2" maxlength="100"></textarea></div>
        <div class="edit-actions">
          <button type="button" class="btn btn-outline btn-sm" @click="showEdit=false">取消</button>
          <button type="submit" class="btn btn-primary btn-sm" :disabled="saving">{{ saving ? '保存中...' : '保存' }}</button>
        </div>
      </form>
    </div>

    <div class="tabs card">
      <button v-for="t in tabs" :key="t.key" :class="['tab', { active: activeTab === t.key }]" @click="switchTab(t.key)">{{ t.label }}</button>
    </div>

    <div v-if="tabLoading" class="spinner"></div>

    <div v-else class="tab-content">
      <div v-if="activeTab === 'info'" class="info-grid">
        <div class="info-item card"><span class="ilabel">用户名</span><span>{{ user.username }}</span></div>
        <div class="info-item card"><span class="ilabel">昵称</span><span>{{ user.nickname || '-' }}</span></div>
        <div class="info-item card"><span class="ilabel">邮箱</span><span>{{ user.email || '-' }}</span></div>
        <div class="info-item card"><span class="ilabel">手机号</span><span>{{ user.phone || '-' }}</span></div>
        <div class="info-item card"><span class="ilabel">性别</span><span>{{ ['未知','男','女'][user.gender||0] }}</span></div>
        <div class="info-item card"><span class="ilabel">注册时间</span><span>{{ user.createTime?.substring(0,10) }}</span></div>
      </div>

      <div v-if="activeTab === 'myPosts'">
        <div v-if="myPosts.length === 0" class="empty">还没有发布过帖子</div>
        <div class="v-grid" v-else>
          <div v-for="v in myPosts" :key="v.id" class="post-card card" @click="$router.push(`/post/${v.id}`)">
            <div class="v-cover"><img :src="coverUrl(v)" :alt="v.title" /><span v-if="imageCount(v) > 1" class="img-badge-sm">{{ imageCount(v) }}张</span></div>
            <div class="v-info"><h4>{{ v.title }}</h4><span>浏览 {{ fmt(v.viewCount) }} · {{ v.createTime?.substring(0,10) }}</span></div>
          </div>
        </div>
      </div>

      <div v-if="activeTab === 'likedPosts'">
        <div v-if="likedPosts.length === 0" class="empty">还没有点赞过帖子</div>
        <div class="v-grid" v-else>
          <div v-for="v in likedPosts" :key="v.id" class="post-card card" @click="$router.push(`/post/${v.id}`)">
            <div class="v-cover"><img :src="coverUrl(v)" :alt="v.title" /><span v-if="imageCount(v) > 1" class="img-badge-sm">{{ imageCount(v) }}张</span></div>
            <div class="v-info"><h4>{{ v.title }}</h4><span>👍 {{ fmt(v.likeCount) }} · {{ v.createTime?.substring(0,10) }}</span></div>
          </div>
        </div>
      </div>

      <div v-if="activeTab === 'favoritedPosts'">
        <div v-if="favPosts.length === 0" class="empty">还没有收藏过帖子</div>
        <div class="v-grid" v-else>
          <div v-for="v in favPosts" :key="v.id" class="post-card card" @click="$router.push(`/post/${v.id}`)">
            <div class="v-cover"><img :src="coverUrl(v)" :alt="v.title" /><span v-if="imageCount(v) > 1" class="img-badge-sm">{{ imageCount(v) }}张</span></div>
            <div class="v-info"><h4>{{ v.title }}</h4><span>⭐ {{ fmt(v.favoriteCount) }} · {{ v.createTime?.substring(0,10) }}</span></div>
          </div>
        </div>
      </div>

      <div v-if="activeTab === 'bookmarks'">
        <div v-if="bookmarkPosts.length === 0" class="empty">稍后再看列表为空</div>
        <div class="v-grid" v-else>
          <div v-for="v in bookmarkPosts" :key="v.id" class="post-card card" style="position:relative">
            <button class="wl-remove-btn" @click.stop="handleRemoveBookmark(v.id)" title="取消稍后看">✕</button>
            <div @click="$router.push(`/post/${v.id}`)">
              <div class="v-cover"><img :src="coverUrl(v)" :alt="v.title" /><span v-if="imageCount(v) > 1" class="img-badge-sm">{{ imageCount(v) }}张</span></div>
              <div class="v-info"><h4>{{ v.title }}</h4><span>浏览 {{ fmt(v.viewCount) }} · {{ v.createTime?.substring(0,10) }}</span></div>
            </div>
          </div>
        </div>
      </div>

      <div v-if="activeTab === 'readHistory'">
        <div v-if="historyPosts.length === 0" class="empty">还没有阅读记录</div>
        <div class="v-grid" v-else>
          <div v-for="v in historyPosts" :key="v.id" class="post-card card" @click="$router.push(`/post/${v.id}`)">
            <div class="v-cover"><img :src="coverUrl(v)" :alt="v.title" /><span v-if="imageCount(v) > 1" class="img-badge-sm">{{ imageCount(v) }}张</span></div>
            <div class="v-info"><h4>{{ v.title }}</h4><span>浏览 {{ fmt(v.viewCount) }} · {{ v.createTime?.substring(0,10) }}</span></div>
          </div>
        </div>
      </div>

      <div v-if="activeTab === 'following'">
        <div v-if="following.length === 0" class="empty">还没有关注任何人</div>
        <div v-for="f in following" :key="f.followId" class="user-row card">
          <div class="u-info" @click="$router.push(`/user/${f.userId}`)">
            <div class="avatar avatar-sm" :style="f.avatar ? {} : { background: authorColor(f.userId) }">
                <img v-if="f.avatar" :src="'/uploads/' + f.avatar" class="avatar-img" />
                <span v-else>{{ (f.nickname||f.username||'?').charAt(0) }}</span>
              </div>
            <div><div class="u-name">{{ f.nickname || f.username }}</div><div class="u-time">关注于 {{ f.createTime?.substring(0,10) }}</div></div>
          </div>
          <button class="btn btn-outline btn-sm" @click="handleUnfollow(f.userId)">取消关注</button>
        </div>
      </div>

      <div v-if="activeTab === 'followers'">
        <div v-if="followers.length === 0" class="empty">还没有粉丝</div>
        <div v-for="f in followers" :key="f.followId" class="user-row card" style="cursor:pointer" @click="$router.push(`/user/${f.userId}`)">
          <div class="avatar avatar-sm" :style="f.avatar ? {} : { background: authorColor(f.userId) }">
                <img v-if="f.avatar" :src="'/uploads/' + f.avatar" class="avatar-img" />
                <span v-else>{{ (f.nickname||f.username||'?').charAt(0) }}</span>
              </div>
          <div><div class="u-name">{{ f.nickname || f.username }}</div><div class="u-time">关注于 {{ f.createTime?.substring(0,10) }}</div></div>
        </div>
      </div>
    </div>
  </div>
  <div v-else class="spinner"></div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { getProfile, updateUser, getFollowing, getFollowers, unfollow, uploadAvatar } from '../api/user'
import { getMyPosts, getPostsByIds, getBookmarkList, getReadHistory, removeBookmark } from '../api/post'
import { getLikedPostIds, getFavoritedPostIds } from '../api/interact'
import { useAuth } from '../store/auth'
import { toast } from '../utils/toast'
import { coverUrl, fmt, imageCount } from '../utils/post'

const auth = useAuth()
const user = ref(null)
const showEdit = ref(false)
const saving = ref(false)
const uploading = ref(false)
const avatarPreview = ref('')
const activeTab = ref('info')
const tabLoading = ref(false)
const myPosts = ref([])
const likedPosts = ref([])
const favPosts = ref([])
const bookmarkPosts = ref([])
const historyPosts = ref([])
const following = ref([])
const followers = ref([])

const editForm = reactive({ nickname: '', email: '', phone: '', gender: 0, signature: '' })
const tabs = [
  { key: 'info', label: '个人信息' }, { key: 'myPosts', label: '我的帖子' },
  { key: 'likedPosts', label: '点赞的帖子' }, { key: 'favoritedPosts', label: '收藏的帖子' },
  { key: 'bookmarks', label: '稍后再看' }, { key: 'readHistory', label: '阅读历史' },
  { key: 'following', label: '我的关注' }, { key: 'followers', label: '我的粉丝' }
]

const initial = computed(() => (user.value?.nickname || user.value?.username || '?').charAt(0).toUpperCase())
const userColor = computed(() => { const c = ['#6c5ce7','#48d1b5','#ff6b6b','#fbbf24']; return c[(user.value?.username||'').length % c.length] })

onMounted(() => loadProfile())

function loadProfile() {
  getProfile().then(res => {
    user.value = res.data
    auth.updateProfile(res.data)
    Object.assign(editForm, { nickname: res.data.nickname||'', email: res.data.email||'', phone: res.data.phone||'', gender: res.data.gender||0, signature: res.data.signature||'' })
  })
}

function switchTab(key) {
  activeTab.value = key; tabLoading.value = true
  if (key === 'myPosts') getMyPosts().then(r => myPosts.value = r.data||[]).finally(() => tabLoading.value = false)
  else if (key === 'likedPosts') {
    getLikedPostIds().then(r => {
      const ids = r.data || []
      if (ids.length) getPostsByIds(ids).then(r2 => likedPosts.value = r2.data||[])
      tabLoading.value = false
    }).catch(() => tabLoading.value = false)
  } else if (key === 'favoritedPosts') {
    getFavoritedPostIds().then(r => {
      const ids = r.data || []
      if (ids.length) getPostsByIds(ids).then(r2 => favPosts.value = r2.data||[])
      tabLoading.value = false
    }).catch(() => tabLoading.value = false)
  } else if (key === 'bookmarks') getBookmarkList({page:1,size:50}).then(r => bookmarkPosts.value = r.data?.records||[]).catch(() => {}).finally(() => tabLoading.value = false)
  else if (key === 'readHistory') getReadHistory({page:1,size:50}).then(r => historyPosts.value = r.data?.records||[]).finally(() => tabLoading.value = false)
  else if (key === 'following') getFollowing().then(r => following.value = r.data||[]).finally(() => tabLoading.value = false)
  else if (key === 'followers') getFollowers().then(r => followers.value = r.data||[]).finally(() => tabLoading.value = false)
  else tabLoading.value = false
}

function saveProfile() {
  saving.value = true
  updateUser({ ...editForm }).then(() => { toast('资料更新成功'); showEdit.value = false; loadProfile() }).finally(() => saving.value = false)
}


    function handleAvatarChange(e) {
      const file = e.target.files[0]
      if (!file) return
      avatarPreview.value = URL.createObjectURL(file)
      uploading.value = true
      const fd = new FormData()
      fd.append('file', file)
      uploadAvatar(fd).then(res => {
        toast('头像更新成功')
        loadProfile()
      }).catch(() => {
        toast('头像上传失败')
        avatarPreview.value = ''
      }).finally(() => {
        uploading.value = false
        e.target.value = ''
      })
    }

function handleUnfollow(uid) { unfollow(uid).then(() => { following.value = following.value.filter(f => f.userId !== uid); toast('已取消关注') }) }
function handleRemoveBookmark(postId) {
  removeBookmark(postId).then(() => {
    bookmarkPosts.value = bookmarkPosts.value.filter(v => v.id !== postId)
    toast('已取消稍后看')
  }).catch(() => {})
}
function authorColor(id) { const c = ['#6c5ce7','#48d1b5','#ff6b6b','#fbbf24']; return c[String(id||'').length % c.length] }
</script>

<style scoped>
.profile { max-width: 900px; margin: 0 auto; }
.profile-head { display: flex; align-items: center; gap: 20px; padding: 24px 28px; margin-bottom: 16px; }
.head-info h1 { font-size: 22px; font-weight: 700; font-family: 'Space Grotesk', sans-serif; }
.uname { color: var(--text3); font-size: 14px; margin-top: 2px; }
.sig { color: var(--text2); font-size: 14px; margin-top: 4px; }
.edit-btn { margin-left: auto; align-self: flex-start; }

.edit-panel { padding: 20px 24px; margin-bottom: 16px; }
.edit-panel h4 { margin-bottom: 16px; font-size: 16px; }
.radio-group { display: flex; gap: 16px; }
.radio { display: flex; align-items: center; gap: 4px; font-size: 14px; color: var(--text2); cursor: pointer; }
.edit-actions { display: flex; gap: 8px; justify-content: flex-end; }

.tabs { display: flex; gap: 4px; padding: 6px; margin-bottom: 16px; flex-wrap: wrap; }
.tab { padding: 10px 20px; border: none; background: transparent; color: var(--text2); font-size: 14px; border-radius: 8px; cursor: pointer; transition: all 0.2s; }
.tab:hover { background: var(--bg4); color: var(--text); }
.tab.active { background: var(--accent); color: #fff; }

.info-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 12px; }
.info-item { padding: 16px 20px; display: flex; flex-direction: column; gap: 4px; }
.ilabel { font-size: 11px; color: var(--text3); text-transform: uppercase; letter-spacing: 0.5px; }
.info-item span:last-child { font-size: 15px; font-weight: 500; }

.v-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; }
.post-card { cursor: pointer; overflow: hidden; transition: all 0.2s; }
.post-card:hover { border-color: var(--accent); transform: translateY(-2px); }
.v-cover { height: 120px; background: #1a1a2e; overflow: hidden; position: relative; }
.v-cover img { width: 100%; height: 100%; object-fit: cover; }
.img-badge-sm { position: absolute; top: 4px; left: 4px; background: rgba(108,92,231,0.85); color: #fff; font-size: 10px; padding: 1px 6px; border-radius: 8px; backdrop-filter: blur(4px); }
.v-info { padding: 10px 12px; }
.v-info h4 { font-size: 14px; font-weight: 500; margin-bottom: 4px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.v-info span { font-size: 12px; color: var(--text3); }

.user-row { display: flex; align-items: center; gap: 12px; padding: 14px 18px; margin-bottom: 8px; }
.u-info { display: flex; align-items: center; gap: 10px; flex: 1; cursor: pointer; }
.u-name { font-size: 15px; font-weight: 500; }
.u-time { font-size: 12px; color: var(--text3); margin-top: 2px; }

.wl-remove-btn {
  position: absolute; top: 6px; right: 6px; z-index: 2;
  width: 24px; height: 24px; border-radius: 50%;
  background: rgba(0,0,0,0.6); border: none; color: #fff; font-size: 12px;
  cursor: pointer; display: flex; align-items: center; justify-content: center;
  transition: all 0.2s;
}
.wl-remove-btn:hover { background: var(--red); }

.avatar-img {
  width: 100%; height: 100%; border-radius: 50%;
  object-fit: cover; display: block;
}
.avatar-upload {
  display: flex; align-items: center; gap: 16px;
  padding: 14px 0; margin-bottom: 8px; cursor: pointer;
  border: 2px dashed var(--border); border-radius: 12px; padding: 16px;
  transition: border-color 0.2s;
}
.avatar-upload:hover { border-color: var(--accent); }
.avatar-upload-preview { transition: background 0.2s; }
.avatar-upload-text { display: flex; flex-direction: column; gap: 2px; }
.avatar-upload-label { font-size: 14px; font-weight: 500; color: var(--text); }
.avatar-upload-hint { font-size: 12px; color: var(--accent2); }
.avatar-file-input { display: none; }
</style>
