import { ApiError } from './apiError'
import { getJson, sendJson, sendWithoutResult } from './httpClient'
import type { Credentials, User } from './types'

// The session is an HttpOnly cookie set by the backend: the browser stores it and sends it with
// every same-origin request, so nothing here reads or keeps a token.

/** GET /auth/me: the signed-in user, or `null` when there is no valid session. */
export async function getCurrentUser(): Promise<User | null> {
  try {
    return await getJson<User>('/auth/me')
  } catch (error) {
    if (error instanceof ApiError && error.isUnauthorized) return null
    throw error
  }
}

export function register(credentials: Credentials): Promise<User> {
  return sendJson('POST', '/auth/register', credentials)
}

export function login(credentials: Credentials): Promise<User> {
  return sendJson('POST', '/auth/login', credentials)
}

export function logout(): Promise<void> {
  return sendWithoutResult('POST', '/auth/logout')
}
