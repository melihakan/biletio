import {Request} from '../../utils/request'
import type {TicketGetAnswer, TicketGetRequest, PaymentCheckoutAnswer, PaymentCheckoutRequest} from './Model'

export const getTicket = async (params: TicketGetRequest, signal?: AbortSignal) => {
    let res = await Request.post<TicketGetAnswer>('/api/v1/tickets/get', params, {signal})

    return res;
}

export const getPaymentCheckout = async (params: PaymentCheckoutRequest) => {
    let res = await Request.post<PaymentCheckoutAnswer>('/api/v1/payments/checkout', params)

    return res;
}
