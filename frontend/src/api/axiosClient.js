import axios from 'axios'

export const api = axios.create({ baseURL: '/api/v1' })

// Kept in memory only: a token in localStorage could be read by any injected script.
let accessToken = null
let onSessionExpired = () => {}
let refreshInFlight = null

export function setAccessToken(token) {
  accessToken = token
}

export function setSessionExpiredHandler(handler) {
  onSessionExpired = handler
}

/** Uses the HttpOnly cookie to get a new access token. Simultaneous callers share one request. */
export function refreshSession() {
  refreshInFlight ??= axios
    .post('/api/v1/auth/refresh')
    .then(({ data }) => {
      setAccessToken(data.accessToken)
      return data
    })
    .finally(() => {
      refreshInFlight = null
    })
  return refreshInFlight
}

// These must work without a valid access token, so they never send one.
const isSessionCall = (url) => /^\/auth\/(login|register|refresh|logout)$/.test(url)

api.interceptors.request.use((config) => {
  if (accessToken && !isSessionCall(config.url)) {
    config.headers.Authorization = `Bearer ${accessToken}`
  }
  return config
})

api.interceptors.response.use(undefined, async (error) => {
  const { config, response } = error
  if (response?.status !== 401 || !config || config.retried || isSessionCall(config.url)) {
    throw error
  }
  try {
    await refreshSession()
  } catch (refreshError) {
    // A network failure does not mean the session ended.
    if (refreshError.response?.status === 401) {
      setAccessToken(null)
      onSessionExpired()
    }
    throw refreshError
  }
  return api({ ...config, retried: true })
})
