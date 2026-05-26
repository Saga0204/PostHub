import request from './request'

export function getPostList(params) {
  return request.get('/content/list', { params })
}

export function getPostDetail(id) {
  return request.get(`/content/detail/${id}`)
}

export function getHotPosts() {
  return request.get('/content/hot')
}

export function uploadPost(formData, onProgress) {
  return request.post('/content/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
    onUploadProgress: onProgress
  })
}

export function getMyPosts() {
  return request.get('/content/my-posts')
}

export function getPostsByIds(ids) {
  return request.post('/content/by-ids', { ids })
}

export function getUserPosts(userId) {
  return request.get(`/content/user/${userId}`)
}

export function getCategories() { return request.get('/content/categories') }
export function getCategoryPosts(categoryId, params) { return request.get(`/content/category/${categoryId}`, { params }) }
export function getRecommendPosts(params) { return request.get('/content/recommend', { params }) }
export function getFollowingPosts(params) { return request.get('/content/following', { params }) }
export function getBookmarkList(params) { return request.get('/content/bookmark/list', { params }) }
export function addBookmark(postId) { return request.post(`/content/bookmark/${postId}`) }
export function removeBookmark(postId) { return request.delete(`/content/bookmark/${postId}`) }
export function getReadHistory(params) { return request.get('/content/read-history', { params }) }
export function recordReadHistory(postId) { return request.post(`/content/read-history/${postId}`) }
export function searchPosts(params) { return request.get('/content/search', { params }) }
export function getSearchHistory() { return request.get('/content/search-history') }
export function clearSearchHistory() { return request.delete('/content/search-history') }
