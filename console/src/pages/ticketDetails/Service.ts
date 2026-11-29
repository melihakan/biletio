import {Request} from '../../utils/request'
import type {TicketGetAnswer, TicketGetRequest} from './Model'

export const getTicket = async (params: TicketGetRequest, signal?: AbortSignal) => {
    let res = await Request.post<TicketGetAnswer>('/api/v1/tickets/get', params, {signal})

    return res;
}
