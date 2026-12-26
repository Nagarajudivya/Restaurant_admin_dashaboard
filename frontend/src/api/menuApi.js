import { api } from './axiosClient.js'

const data = (response) => response.data
const categories = (restaurantId) => `/restaurants/${restaurantId}/categories`
const items = (restaurantId) => `/restaurants/${restaurantId}/menu-items`

export const listCategories = (restaurantId, signal) =>
  api.get(categories(restaurantId), { signal }).then(data)
export const createCategory = (restaurantId, body) =>
  api.post(categories(restaurantId), body).then(data)
export const updateCategory = (restaurantId, id, body) =>
  api.put(`${categories(restaurantId)}/${id}`, body).then(data)
export const deleteCategory = (restaurantId, id) => api.delete(`${categories(restaurantId)}/${id}`)

export const listItems = (restaurantId, params, signal) =>
  api.get(items(restaurantId), { params, signal }).then(data)
export const getItem = (restaurantId, id, signal) =>
  api.get(`${items(restaurantId)}/${id}`, { signal }).then(data)
export const createItem = (restaurantId, body) => api.post(items(restaurantId), body).then(data)
export const updateItem = (restaurantId, id, body) =>
  api.put(`${items(restaurantId)}/${id}`, body).then(data)
export const setItemAvailable = (restaurantId, id, available) =>
  api.patch(`${items(restaurantId)}/${id}/availability`, { available }).then(data)
export const deleteItem = (restaurantId, id) => api.delete(`${items(restaurantId)}/${id}`)

export function uploadItemImage(restaurantId, id, file) {
  const form = new FormData()
  form.append('file', file)
  return api.put(`${items(restaurantId)}/${id}/image`, form).then(data)
}
