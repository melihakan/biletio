import {Request} from '../../utils/request'
import type {EventGetAnswer, EventGetRequest, TicketCreateAnswer, TicketCreateRequest} from './Model'

export const getEvent = async (params: EventGetRequest, signal?: AbortSignal) => {
    let res = await Request.post<EventGetAnswer>('/api/v1/events/get', params, {signal})

    return res;
}

export const createTicket = async (params: TicketCreateRequest, idempotencyKey: string) => {
    let res = await Request.post<TicketCreateAnswer>('/api/v1/tickets/create', params, {idempotencyKey})

    return res;
}
