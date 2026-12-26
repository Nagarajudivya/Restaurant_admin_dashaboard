import { api } from './axiosClient.js'

export const getStatistics = (signal) =>
  api.get('/admin/statistics', { signal }).then((r) => r.data)
export const listRestaurants = (params, signal) =>
  api.get('/admin/restaurants', { params, signal }).then((r) => r.data)
export const setRestaurantStatus = (id, status) =>
  api.patch(`/admin/restaurants/${id}/status`, { status }).then((r) => r.data)
export const listUsers = (params, signal) =>
  api.get('/admin/users', { params, signal }).then((r) => r.data)
export const setUserActive = (id, active) =>
  api.patch(`/admin/users/${id}/status`, { active }).then((r) => r.data)
