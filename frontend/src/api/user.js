import request from './request'

export function login(data) {
  return request.post('/user/login', data)
}

export function register(data) {
  return request.post('/user/register', data)
}

export function getProfile() {
  return request.get('/user/profile')
}

export function updateUser(data) {
  return request.put('/user/update', data)
}

export function getUserInfo(id) {
  return request.get(`/user/info/${id}`)
}

export function follow(followUserId) {
  return request.post(`/user/follow/${followUserId}`)
}

export function unfollow(followUserId) {
  return request.delete(`/user/follow/${followUserId}`)
}

export function getFollowStatus(followUserId) {
  return request.get(`/user/follow/status/${followUserId}`)
}

export function getFollowing() {
  return request.get('/user/following')
}

export function getFollowers() {
  return request.get('/user/followers')
}

export function getMutualFollows(targetUserId) { return request.get(`/user/mutual-follows/${targetUserId}`) }
export function getSuggestedUsers(limit = 10) { return request.get('/user/suggested', { params: { limit } }) }

export function uploadAvatar(formData) {
  return request.post('/user/avatar', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}
