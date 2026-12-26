import { api } from './axiosClient.js'

const base = (restaurantId) => `/restaurants/${restaurantId}/staff`

export const listStaff = (restaurantId, signal) =>
  api.get(base(restaurantId), { signal }).then((r) => r.data)
export const createStaff = (restaurantId, body) =>
  api.post(base(restaurantId), body).then((r) => r.data)
export const setStaffActive = (restaurantId, id, active) =>
  api.patch(`${base(restaurantId)}/${id}`, { active }).then((r) => r.data)
export const resetStaffPassword = (restaurantId, id, temporaryPassword) =>
  api.post(`${base(restaurantId)}/${id}/reset-password`, { temporaryPassword })
