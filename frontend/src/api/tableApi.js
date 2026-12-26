import { api } from './axiosClient.js'

const base = (restaurantId) => `/restaurants/${restaurantId}/tables`

export const listTables = (restaurantId, signal) =>
  api.get(base(restaurantId), { signal }).then((r) => r.data)
export const createTable = (restaurantId, body) =>
  api.post(base(restaurantId), body).then((r) => r.data)
export const updateTable = (restaurantId, id, body) =>
  api.put(`${base(restaurantId)}/${id}`, body).then((r) => r.data)
export const deleteTable = (restaurantId, id) => api.delete(`${base(restaurantId)}/${id}`)
