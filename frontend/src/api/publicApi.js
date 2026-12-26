import axios from 'axios'

// Customers are not logged in, so this client never sends or refreshes a token.
const publicApi = axios.create({ baseURL: '/api/v1/public' })

export const resolveQr = (token, signal) =>
  publicApi.get(`/qr/${encodeURIComponent(token)}`, { signal }).then((r) => r.data)

export const getPublicMenu = (token, signal) =>
  publicApi.get(`/qr/${encodeURIComponent(token)}/menu`, { signal }).then((r) => r.data)

/** The key lets the server recognise a repeated request and return the first order. */
export const placeOrder = (order, orderKey) =>
  publicApi
    .post('/orders', order, { headers: { 'Idempotency-Key': orderKey }, timeout: 20_000 })
    .then((r) => r.data)

export const getOrder = (publicId, signal) =>
  publicApi.get(`/orders/${encodeURIComponent(publicId)}`, { signal }).then((r) => r.data)

export const cancelOrder = (publicId) =>
  publicApi.post(`/orders/${encodeURIComponent(publicId)}/cancel`).then((r) => r.data)
