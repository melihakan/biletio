import {LoginSession} from '../models/general'

const storageKey = 'biletio.session'
const listeners = new Set<() => void>()
let notice = ''

const removeStoredSession = () => {
    try {
        sessionStorage.removeItem(storageKey)
    } catch {
    }
}

const createSession = (accessToken: string, expiresAt: number, email: string) => {
    const encodedClaims = accessToken.split('.')[1]
    const claims: {sub?: string; role?: string; exp?: number} = JSON.parse(
        atob(encodedClaims.replace(/-/g, '+').replace(/_/g, '/')))
    if (typeof claims.sub !== 'string' || !claims.sub || (claims.role !== 'ADMIN' && claims.role !== 'STUDENT')
        || typeof claims.exp !== 'number' || !Number.isFinite(claims.exp)
        || !Number.isFinite(expiresAt)) {
        throw new Error('Giriş yanıtı geçersiz.')
    }
    const expiration = Math.min(expiresAt, claims.exp * 1000)
    if (expiration <= Date.now()) throw new Error('Oturum süren doldu.')
    return Object.assign(new LoginSession(), {
        accessToken, expiresAt: expiration, userId: claims.sub, role: claims.role, email,
    })
}

const restoreSession = (): LoginSession | null => {
    try {
        const stored = sessionStorage.getItem(storageKey)
        if (!stored) return null
        const saved: unknown = JSON.parse(stored)
        if (typeof saved !== 'object' || saved === null || !('accessToken' in saved)
            || !('expiresAt' in saved) || !('email' in saved)
            || typeof saved.accessToken !== 'string' || typeof saved.expiresAt !== 'number'
            || typeof saved.email !== 'string') {
            throw new Error('Oturum kaydı geçersiz.')
        }
        return createSession(saved.accessToken, saved.expiresAt, saved.email)
    } catch {
        removeStoredSession()
        return null
    }
}

let session: LoginSession | null = restoreSession()

export const getSession = () => { return session }
export const getSessionNotice = () => { return notice }

export const subscribeSession = (listener: () => void) => {
    listeners.add(listener)
    return () => { listeners.delete(listener) }
}

export const openSession = (accessToken: string, expiresIn: number, email: string) => {
    session = createSession(accessToken, Date.now() + expiresIn * 1000, email)
    try {
        sessionStorage.setItem(storageKey, JSON.stringify(session))
    } catch {
        removeStoredSession()
    }
    notice = ''
    listeners.forEach(listener => listener())
}

export const closeSession = (message = '') => {
    session = null
    removeStoredSession()
    notice = message
    listeners.forEach(listener => listener())
}
