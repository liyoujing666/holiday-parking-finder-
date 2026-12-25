export const TOKEN_KEY = 'gusu_parking_token'
export const USER_KEY = 'gusu_parking_user'

export function readToken() {
  try { return localStorage.getItem(TOKEN_KEY) || '' } catch { return '' }
}

export function readUser() {
  try { return JSON.parse(localStorage.getItem(USER_KEY) || 'null') } catch { return null }
}

export function saveSession(token, user) {
  try {
    localStorage.setItem(TOKEN_KEY, token)
    localStorage.setItem(USER_KEY, JSON.stringify(user))
  } catch { /* 隐私模式下仅保留内存态 */ }
}

export function clearSession() {
  try {
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  } catch { /* ignore */ }
}
