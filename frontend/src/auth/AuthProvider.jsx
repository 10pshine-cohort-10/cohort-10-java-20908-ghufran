import { useCallback, useEffect, useRef, useState } from 'react'
import { api } from '../api/client'
import { usersApi } from '../api/users'
import { AuthContext } from './AuthContext'
import { session } from './session'

// Holds "who is logged in" for the whole app.
export function AuthProvider({ children }) {
  // useState: React re-draws the screen whenever this value changes.
  // The function form runs only on the first render: it restores the login after a page refresh.
  const [user, setUser] = useState(() => (session.getToken() ? session.getUser() : null))

  // useRef: a value that survives re-draws without causing one. It numbers the login/register requests.
  const latestRequest = useRef(0)
  const passwordChangeLock = useRef(false)
  const [isChangingPassword, setIsChangingPassword] = useState(false)

  // Only the NEWEST login/register request may start a session. If the user switched tabs and sent a
  // second one, a late answer to the first is ignored.
  const authenticate = useCallback(async (url, body) => {
    latestRequest.current += 1
    const requestNumber = latestRequest.current
    const { data } = await api.post(url, body)
    if (requestNumber !== latestRequest.current) return
    if (!session.startSession(data.token, data.user)) {
      const error = new Error('Browser storage is blocked')
      error.userMessage = 'Your browser is blocking storage, so you cannot log in. Allow site data and try again.'
      throw error
    }
    setUser(data.user)
  }, [])

  const login = useCallback(
    (identifier, password) => authenticate('/auth/login', { identifier, password }),
    [authenticate],
  )

  const register = useCallback((form) => authenticate('/auth/register', form), [authenticate])

  const logout = useCallback(() => {
    session.advanceGeneration()
    session.clear()
    setUser(null)
  }, [])

  // After a password change the server sends a new token; without it the next request would log us out.
  // It is saved only if the SAME session is still active: if the user logged out (or someone else logged in)
  // while waiting, the late answer is ignored. Returns true when this session was updated.
  const changePassword = useCallback(async (currentPassword, newPassword) => {
    if (passwordChangeLock.current) return false
    passwordChangeLock.current = true
    setIsChangingPassword(true)
    const tokenBefore = session.getToken()
    const generationBefore = session.getGeneration()
    session.beginPasswordChange(tokenBefore, generationBefore)
    try {
      const data = await usersApi.changePassword(currentPassword, newPassword)
      if (session.getToken() !== tokenBefore || session.getGeneration() !== generationBefore) return false
      if (!session.save(data.token, data.user)) {
        logout()
        return false
      }
      setUser(data.user)
      return true
    } catch (error) {
      if (error.response?.status === 401 && session.getToken() === tokenBefore
        && session.getGeneration() === generationBefore) logout()
      if (!error.response || error.response.status >= 500) {
        error.passwordOutcomeUnknown = true
        error.userMessage = 'Password change may have succeeded, but the response was not confirmed. Sign in again using your new password; if that fails, try your previous password.'
      }
      throw error
    } finally {
      session.endPasswordChange(tokenBefore, generationBefore)
      passwordChangeLock.current = false
      setIsChangingPassword(false)
    }
  }, [logout])

  // useEffect: code that connects React to the outside world, here a browser event.
  // The returned function is the clean-up: it removes the listener when no longer needed.
  useEffect(() => {
    window.addEventListener('auth:expired', logout)
    return () => window.removeEventListener('auth:expired', logout)
  }, [logout])

  return (
    <AuthContext.Provider value={{ user, login, register, logout, changePassword, isChangingPassword }}>
      {children}
    </AuthContext.Provider>
  )
}
