import { api } from './axiosClient.js'

const base = (restaurantId) => `/restaurants/${restaurantId}/qr-codes`
const data = (response) => response.data

export const listQrCodes = (restaurantId, signal) =>
  api.get(base(restaurantId), { signal }).then(data)
export const generateQrCodes = (restaurantId, tableIds) =>
  api.post(base(restaurantId), { tableIds }).then(data)
export const replaceQrCode = (restaurantId, id) =>
  api.post(`${base(restaurantId)}/${id}/regenerate`).then(data)
export const setQrStatus = (restaurantId, id, status) =>
  api.patch(`${base(restaurantId)}/${id}`, { status }).then(data)

/** Returns the image as a Blob. A plain <img> address would not send the access token. */
export const getQrImage = (restaurantId, id, { format, size = 512 }, signal) =>
  api
    .get(`${base(restaurantId)}/${id}/image`, { params: { format, size }, responseType: 'blob', signal })
    .then(data)
