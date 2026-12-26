import { api } from './axiosClient.js'

const base = (restaurantId) => `/restaurants/${restaurantId}/orders`
// Sends a list as status=NEW&status=READY, which is what Spring expects.
const paramsSerializer = { indexes: null }

export const listOrders = (restaurantId, params, signal) =>
  api.get(base(restaurantId), { params, paramsSerializer, signal }).then((r) => r.data)
export const getOrderDetails = (restaurantId, id, signal) =>
  api.get(`${base(restaurantId)}/${id}`, { signal }).then((r) => r.data)
export const changeOrderStatus = (restaurantId, id, body) =>
  api.patch(`${base(restaurantId)}/${id}/status`, body).then((r) => r.data)
