<template>
  <div class="upload-page">
    <div class="upload-box card">
      <h2>发布帖子</h2>
      <p class="sub">分享你的生活，记录美好瞬间</p>
      <form @submit.prevent="handleUpload">
        <div class="form-group">
          <label class="form-label">标题 *</label>
          <input v-model="form.title" class="input" placeholder="给你的帖子起个吸引人的标题" maxlength="100" required />
        </div>
        <div class="form-group">
          <label class="form-label">内容</label>
          <textarea v-model="form.content" class="input textarea" placeholder="分享一下你的想法吧..." maxlength="5000" rows="5"></textarea>
        </div>
        <div class="form-group">
          <label class="form-label">标签</label>
          <input v-model="form.tags" class="input" placeholder="多个标签用逗号分隔，如：美食,旅行,摄影" maxlength="200" />
        </div>
        <div class="form-group">
          <label class="form-label">分区</label>
          <select v-model="form.categoryId" class="input select-input">
            <option :value="0">未分类</option>
            <option v-for="cat in categories" :key="cat.id" :value="cat.id">{{ cat.name }}</option>
          </select>
        </div>
        <div class="form-group">
          <label class="form-label">图片 *（最多 9 张，每张最大 50MB）</label>
          <input type="file" ref="imageInput" accept="image/*" multiple @change="onImagesChange" style="display:none" />
          <div v-if="imageFiles.length < 9" class="file-zone" @click="$refs.imageInput.click()">
            <span class="hint">+ 点击选择图片（{{ imageFiles.length }}/9）</span>
          </div>

          <!-- Drag-to-reorder previews -->
          <div v-if="imageFiles.length > 0" class="preview-area">
            <VueDraggable v-model="localFileList" ghost-class="drag-ghost" chosen-class="drag-chosen" :animation="200" @update:modelValue="onDragReorder" class="preview-row">
              <div v-for="(item, i) in localFileList" :key="item.uid" class="preview-item">
                <img :src="item.preview" class="preview-img" />
                <span class="preview-index">{{ i + 1 }}</span>
                <button type="button" class="preview-remove" @click.stop="removeImage(i)">✕</button>
              </div>
            </VueDraggable>
          </div>
        </div>

        <!-- Upload progress bar -->
        <div v-if="uploading" class="progress-wrap">
          <div class="progress-bar"><div class="progress-fill" :style="{ width: progress + '%' }"></div></div>
          <span class="progress-text">{{ progress }}%</span>
        </div>

        <button type="submit" class="btn btn-primary" style="height:44px;padding:0 40px;font-size:15px;" :disabled="uploading">
          {{ uploading ? '发布中...' : '发布帖子' }}
        </button>
      </form>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { VueDraggable } from 'vuedraggable'
import { uploadPost } from '../api/post'
import request from '../api/request'
import { toast } from '../utils/toast'

const router = useRouter()
const imageInput = ref(null)
const uploading = ref(false)
const progress = ref(0)

// Local list for vuedraggable — each item has uid, file, name, preview
const localFileList = ref([])
// Actual File objects in display order (synced from localFileList after drag)
const imageFiles = ref([])
// Internal UID counter
let uidCounter = 0

const form = reactive({ title: '', content: '', tags: '', categoryId: 0 })
const categories = ref([])

onMounted(() => { request.get('/content/categories').then(res => { categories.value = res.data || [] }) })

function onImagesChange(e) {
  const files = Array.from(e.target.files)
  for (const file of files) {
    if (imageFiles.value.length >= 9) {
      toast('最多只能上传 9 张图片', 'warning')
      break
    }
    if (file.size > 50 * 1024 * 1024) {
      toast(`图片 "${file.name}" 超过 50MB`, 'warning')
      continue
    }
    const item = {
      uid: ++uidCounter,
      file: file,
      name: file.name,
      preview: URL.createObjectURL(file)
    }
    localFileList.value.push(item)
    imageFiles.value.push(file)
  }
  e.target.value = ''
}

function removeImage(index) {
  localFileList.value.splice(index, 1)
  imageFiles.value.splice(index, 1)
}

function onDragReorder(list) {
  // Update imageFiles to match new order from localFileList
  imageFiles.value = list.map(item => item.file)
}

function handleUpload() {
  if (!form.title) { toast('请填写标题', 'warning'); return }
  if (imageFiles.value.length === 0) { toast('请至少选择一张图片', 'warning'); return }
  const fd = new FormData()
  fd.append('title', form.title)
  fd.append('content', form.content || '')
  fd.append('tags', form.tags || '')
  fd.append('categoryId', form.categoryId)
  imageFiles.value.forEach(file => fd.append('images', file))
  uploading.value = true
  progress.value = 0
  uploadPost(fd, (e) => {
    if (e.total) progress.value = Math.round((e.loaded / e.total) * 100)
  }).then(() => { toast('发布成功'); router.push('/') }).finally(() => { uploading.value = false })
}
</script>

<style scoped>
.upload-page { display: flex; justify-content: center; }
.upload-box { width: 680px; padding: 36px 40px; }
.upload-box h2 { font-size: 22px; font-weight: 700; font-family: 'Space Grotesk', sans-serif; }
.sub { color: var(--text3); font-size: 14px; margin-bottom: 24px; margin-top: 4px; }
.file-zone {
  display: flex; align-items: center; padding: 14px 16px; border: 2px dashed var(--border);
  border-radius: 10px; cursor: pointer; transition: all 0.2s;
}
.file-zone:hover { border-color: var(--accent); background: rgba(108,92,231,0.05); }
.hint { color: var(--text3); font-size: 14px; }
.select-input { width: 100%; padding: 12px 14px; background: var(--bg3); border: 1px solid var(--border); border-radius: var(--radius-sm); color: var(--text); font-size: 14px; appearance: none; cursor: pointer; }
.select-input:focus { outline: none; border-color: var(--accent); }

.preview-area { margin-top: 12px; }
.preview-row { display: flex; flex-wrap: wrap; gap: 10px; }
.preview-item { position: relative; width: 100px; height: 100px; border-radius: 8px; overflow: hidden; cursor: grab; }
.preview-item:active { cursor: grabbing; }
.preview-img { width: 100%; height: 100%; object-fit: cover; pointer-events: none; }
.preview-index {
  position: absolute; top: 4px; left: 4px;
  width: 20px; height: 20px; border-radius: 50%;
  background: rgba(108,92,231,0.9); color: #fff;
  font-size: 11px; display: flex; align-items: center;
  justify-content: center; font-weight: 600;
}
.preview-remove {
  position: absolute; top: 4px; right: 4px;
  width: 22px; height: 22px; border-radius: 50%;
  background: rgba(0,0,0,0.6); border: none; color: #fff;
  font-size: 12px; cursor: pointer; display: flex; align-items: center;
  justify-content: center; transition: all 0.2s;
}
.preview-remove:hover { background: var(--red); }

.drag-ghost { opacity: 0.4; transform: scale(0.95); }
.drag-chosen { box-shadow: 0 0 0 2px var(--accent); }

.progress-wrap { display: flex; align-items: center; gap: 12px; margin-bottom: 16px; }
.progress-bar { flex: 1; height: 8px; background: var(--bg4); border-radius: 4px; overflow: hidden; }
.progress-fill { height: 100%; background: linear-gradient(90deg, var(--accent), var(--accent2)); border-radius: 4px; transition: width 0.3s; }
.progress-text { font-size: 13px; color: var(--accent2); font-weight: 600; min-width: 40px; }
</style>
