import { api } from './axiosClient.js'

const data = (response) => response.data
const base = (id) => `/restaurants/${id}`

export const createRestaurant = (body) => api.post('/restaurants', body).then(data)
export const getRestaurant = (id, signal) => api.get(base(id), { signal }).then(data)
export const updateRestaurant = (id, body) => api.put(base(id), body).then(data)

/** kind is "logo" or "cover". */
export function uploadRestaurantImage(id, kind, file) {
  const form = new FormData()
  form.append('file', file)
  return api.put(`${base(id)}/${kind}`, form).then(data)
}

export const getSettings = (id, signal) => api.get(`${base(id)}/settings`, { signal }).then(data)
export const updateSettings = (id, body) => api.put(`${base(id)}/settings`, body).then(data)

export const getWorkingHours = (id, signal) =>
  api.get(`${base(id)}/working-hours`, { signal }).then((r) => r.data.hours)
export const saveWorkingHours = (id, hours) =>
  api.put(`${base(id)}/working-hours`, { hours }).then((r) => r.data.hours)
