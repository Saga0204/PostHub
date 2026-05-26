import request from './request'

export function getNotifications(page = 1, size = 20) {
  return request.get('/notification/list', { params: { page, size } })
}

export function getUnreadCount() {
  return request.get('/notification/unread-count')
}

export function markRead(id) {
  return request.post(`/notification/read/${id}`)
}

export function markAllRead() {
  return request.post('/notification/read-all')
}
