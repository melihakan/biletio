export type TicketState = 'PENDING_RESERVATION' | 'PENDING_PAYMENT' | 'RELEASING_CAPACITY' | 'CONFIRMED' | 'FAILED'
export type TicketFailureReason = 'CAPACITY_REJECTED' | 'PAYMENT_FAILED' | 'RESERVATION_EXPIRED'

export class TicketEntity {
    id = 0
    eventId = 0
    state: TicketState = 'PENDING_RESERVATION'
    amountMinor?: number
    currency?: string
    failureReason?: TicketFailureReason
    expiresAt?: string
    createdAt = ''
    updatedAt = ''
}

export const ticketStateLabels: Record<TicketState, string> = {
    PENDING_RESERVATION: 'Kontenjan ayrılıyor',
    PENDING_PAYMENT: 'Ödeme bekleniyor',
    RELEASING_CAPACITY: 'Kontenjan iade ediliyor',
    CONFIRMED: 'Onaylandı',
    FAILED: 'Tamamlanamadı',
}

export const isPending = (state: TicketState) => {
    return state !== 'CONFIRMED' && state !== 'FAILED'
}
