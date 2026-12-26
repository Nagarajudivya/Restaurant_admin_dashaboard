import axios from 'axios'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { api, setAccessToken, setSessionExpiredHandler } from './axiosClient.js'

const reply = (config, status, data = {}) => {
  const response = { config, status, data, headers: {} }
  return status < 400
    ? Promise.resolve(response)
    : Promise.reject(new axios.AxiosError('failed', undefined, config, null, response))
}

const expired = vi.fn()

beforeEach(() => {
  setAccessToken('old')
  setSessionExpiredHandler(expired)
  api.defaults.adapter = (config) =>
    reply(config, config.headers.Authorization === 'Bearer new' ? 200 : 401, { ok: true })
})
afterEach(() => {
  vi.restoreAllMocks()
  expired.mockReset()
})

test('parallel requests with an expired token share one refresh and then succeed', async () => {
  const refresh = vi.spyOn(axios, 'post').mockResolvedValue({ data: { accessToken: 'new' } })
  const results = await Promise.all([api.get('/a'), api.get('/b')])
  expect(results.map((r) => r.status)).toEqual([200, 200])
  expect(refresh).toHaveBeenCalledTimes(1)
})

test('ends the session when the refresh token is rejected', async () => {
  vi.spyOn(axios, 'post').mockRejectedValue({ response: { status: 401 } })
  await expect(api.get('/a')).rejects.toBeDefined()
  expect(expired).toHaveBeenCalledTimes(1)
})

test('keeps the session when the refresh fails because of the network', async () => {
  vi.spyOn(axios, 'post').mockRejectedValue(new Error('offline'))
  await expect(api.get('/a')).rejects.toThrow('offline')
  expect(expired).not.toHaveBeenCalled()
})

test('a wrong password does not trigger a refresh', async () => {
  const refresh = vi.spyOn(axios, 'post')
  await expect(api.post('/auth/login', {})).rejects.toBeDefined()
  expect(refresh).not.toHaveBeenCalled()
})
