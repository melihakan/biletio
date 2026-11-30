import {closeSession, getSession} from './session'

export class RequestError extends Error {
    readonly status: number

    constructor(message: string, status: number) {
        super(message)
        this.status = status
    }
}

export class RequestOptions {
    authenticated = true
    signal?: AbortSignal
    idempotencyKey?: string
}

const post = async <TAnswer>(path: string, params: unknown, options: Partial<RequestOptions> = {}): Promise<TAnswer> => {
    const authenticated = options.authenticated !== false
    const session = getSession()
    if (authenticated && (!session || session.expiresAt <= Date.now())) {
        closeSession('Oturum süren doldu. Yeniden giriş yap.')
        throw new RequestError('Oturum süren doldu.', 401)
    }
    const headers: Record<string, string> = {'Content-Type': 'application/json'}
    if (authenticated && session) headers.Authorization = 'Bearer ' + session.accessToken
    if (options.idempotencyKey) headers['Idempotency-Key'] = options.idempotencyKey

    let response: Response
    try {
        response = await fetch(path, {method: 'POST', headers, body: JSON.stringify(params), signal: options.signal})
    } catch (error) {
        if (options.signal?.aborted) throw error
        throw new RequestError('Sunucuya ulaşılamadı. Bağlantını kontrol edip tekrar dene.', 0)
    }
    if (!response.ok) {
        if (response.status === 401 && authenticated) closeSession('Oturumun sona erdi. Yeniden giriş yap.')
        const messages: Record<number, string> = {
            400: 'Girdiğin bilgileri kontrol et.',
            401: authenticated ? 'Yeniden giriş yapmalısın.' : 'E-posta veya parola hatalı.',
            403: 'Bu işlem için yetkin bulunmuyor.',
            404: 'İstenen kayıt bulunamadı.',
            409: 'İşlem mevcut kayıtla çakışıyor. Bilgileri kontrol edip tekrar dene.',
            503: 'Ödeme servisine şu anda ulaşılamıyor. Rezervasyon süren dolmadan tekrar deneyebilirsin.',
        }
        throw new RequestError(messages[response.status] ?? 'İşlem tamamlanamadı. Lütfen tekrar dene.', response.status)
    }
    if (response.status === 204) return undefined as TAnswer
    const answer = await response.json() as TAnswer & { status?: string }
    if (answer.status && answer.status !== 'SUCCESS' && answer.status !== 'ACCEPTED') {
        throw new RequestError('İşlem tamamlanamadı. Lütfen tekrar dene.', response.status)
    }
    return answer
}

export const Request = {post}
export default Request
