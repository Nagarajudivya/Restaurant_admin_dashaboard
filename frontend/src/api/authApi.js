import { api } from './axiosClient.js'

export const login = (credentials) => api.post('/auth/login', credentials).then((r) => r.data)
export const register = (details) => api.post('/auth/register', details).then((r) => r.data)
export const logout = () => api.post('/auth/logout')
export const getMe = () => api.get('/auth/me').then((r) => r.data)
export const changePassword = (body) => api.post('/auth/change-password', body)
