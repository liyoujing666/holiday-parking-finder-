import http from './http'

/* ---------------- 公共查询 ---------------- */
export const getDestinations = () => http.get('/destinations')
export const getCalendar = (year, month) => http.get('/calendar', { params: { year, month } })
export const getNextHoliday = (from) => http.get('/calendar/next-holiday', from ? { params: { from } } : undefined)
export const getLots = () => http.get('/lots')
export const getLotDetail = (id, date) => http.get(`/lots/${id}`, { params: date ? { date } : undefined })
export const getRecommendations = (payload) => http.post('/recommendations', payload)
export const getParkingPlan = (payload) => http.post('/plans/parking', payload)
export const interpretAssistant = (message) => http.post('/assistant/interpret', { message })

/* ---------------- 认证 ---------------- */
export const login = (payload) => http.post('/auth/login', payload)
export const register = (payload) => http.post('/auth/register', payload)
export const getMe = () => http.get('/auth/me')

/* ---------------- 收藏与上报 ---------------- */
export const getFavorites = () => http.get('/favorites')
export const addFavorite = (lotId) => http.post(`/favorites/${lotId}`)
export const removeFavorite = (lotId) => http.delete(`/favorites/${lotId}`)
export const createReport = (payload) => http.post('/reports', payload)
export const getMyReports = (params) => http.get('/reports/mine', { params })

/* ---------------- 管理后台 ---------------- */
export const getAdminOverview = () => http.get('/admin/overview')
export const getAdminReports = (params) => http.get('/admin/reports', { params })
export const reviewReport = (id, payload) => http.post(`/admin/reports/${id}/review`, payload)
export const getAdminLots = (params) => http.get('/admin/lots', { params })
export const getAdminLot = (id) => http.get(`/admin/lots/${id}`)
export const createAdminLot = (payload) => http.post('/admin/lots', payload)
export const updateAdminLot = (id, payload) => http.put(`/admin/lots/${id}`, payload)
export const deleteAdminLot = (id) => http.delete(`/admin/lots/${id}`)
export const getAdminHolidays = (params) => http.get('/admin/holidays', { params })
export const upsertHoliday = (payload) => http.post('/admin/holidays', payload)
export const deleteHoliday = (date) => http.delete(`/admin/holidays/${date}`)
