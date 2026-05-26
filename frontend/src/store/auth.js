import { reactive } from 'vue'

const state = reactive({
  isLogin: !!localStorage.getItem('token'),
  username: loadUsername(),
  nickname: loadNickname(),
  userId: localStorage.getItem('userId') || '',
  avatar: loadAvatar()
})

function loadAvatar() {
  const user = localStorage.getItem('user')
  return user ? (JSON.parse(user).avatar || '') : ''
}

function loadUsername() {
  const user = localStorage.getItem('user')
  return user ? (JSON.parse(user).username || '') : ''
}

function loadNickname() {
  const user = localStorage.getItem('user')
  return user ? (JSON.parse(user).nickname || JSON.parse(user).username || '') : ''
}

export function useAuth() {
  function setLogin(token, userData) {
    localStorage.setItem('token', token)
    localStorage.setItem('user', JSON.stringify(userData))
    if (userData.userId) localStorage.setItem('userId', userData.userId)
    state.isLogin = true
    state.username = userData.username
    state.nickname = userData.nickname || userData.username
    state.userId = userData.userId || ''
    state.avatar = userData.avatar || ''
  }

  function setLogout() {
    localStorage.removeItem('token')
    localStorage.removeItem('user')
    localStorage.removeItem('userId')
    state.isLogin = false
    state.username = ''
    state.nickname = ''
    state.userId = ''
    state.avatar = ''
  }

  function updateProfile(userData) {
    localStorage.setItem('user', JSON.stringify(userData))
    state.username = userData.username || state.username
    state.nickname = userData.nickname || state.nickname
    state.avatar = userData.avatar || state.avatar
  }

  return { state, setLogin, setLogout, updateProfile }
}
