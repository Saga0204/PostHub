import request from './request'

export function toggleLike(contentId) {
  return request.post(`/interact/like/${contentId}`)
}

export function addCoin(contentId, amount) {
  return request.post(`/interact/coin/${contentId}`, null, { params: { amount } })
}

export function toggleFavorite(contentId) {
  return request.post(`/interact/favorite/${contentId}`)
}

export function addComment(data) {
  return request.post('/interact/comment', data)
}

export function getComments(contentId, params) {
  return request.get(`/interact/comments/${contentId}`, { params })
}

export function getInteractStatus(contentId) {
  return request.get(`/interact/status/${contentId}`)
}

export function getLikedPostIds() {
  return request.get('/interact/liked-videos')
}

export function getFavoritedPostIds() {
  return request.get('/interact/favorited-videos')
}
