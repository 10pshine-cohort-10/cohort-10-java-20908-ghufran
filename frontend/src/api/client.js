import axios from 'axios'
import { session } from '../auth/session'

// One configured axios "messenger" that every part of the app uses to talk to the Spring Boot API.
export const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL ?? 'http://localhost:8080/api',
  timeout: 15000,
})

// REQUEST interceptor: runs before every request. Attaches the JWT, so we never repeat this code.
api.interceptors.request.use((config) => {
  const token = session.getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// RESPONSE interceptor: if the server says 401 on a protected url, the token is expired/invalid.
// We announce it with an event; the AuthProvider listens and logs the user out.
api.interceptors.response.use(
  (response) => response,
  (error) => {
    const isAuthCall = error.config?.url?.startsWith('/auth/')
    // an answer to a request sent with an earlier token (before a new login or a password change)
    // says nothing about the session we have now
    const token = session.getToken()
    const sentWithCurrentToken = Boolean(token) && error.config?.headers?.Authorization === `Bearer ${token}`
    if (error.response?.status === 401 && !isAuthCall && sentWithCurrentToken) {
      const deferred = session.deferExpiredToken(token)
      if (!deferred) window.dispatchEvent(new Event('auth:expired'))
    }
    return Promise.reject(error)
  },
)
