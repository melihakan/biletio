import { LoginSession } from '../models/general'

let session: LoginSession | null = null
let notice = ''
const listeners = new Set<() => void>()

export const getSession = () => { return session }
export const getSessionNotice = () => { return notice }
export const subscribeSession = (listener: () => void) => {
  listeners.add(listener)
  return () => { listeners.delete(listener) }
}

export const openSession = (accessToken: string, expiresIn: number, email: string) => {
  const encodedClaims = accessToken.split('.')[1]
  const claims: { sub?: string; role?: string } = JSON.parse(atob(encodedClaims.replace(/-/g, '+').replace(/_/g, '/')))
  if (!claims.sub || (claims.role !== 'ADMIN' && claims.role !== 'STUDENT')) {
    throw new Error('Giriş yanıtı geçersiz.')
  }
  // Claims select the UI menu; every API request is independently authorised by the backend.
  session = Object.assign(new LoginSession(), { accessToken, expiresAt: Date.now() + expiresIn * 1000,
    userId: claims.sub, role: claims.role, email })
  notice = ''
  listeners.forEach(listener => listener())
}

export const closeSession = (message = '') => {
  session = null
  notice = message
  listeners.forEach(listener => listener())
}
