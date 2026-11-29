import {Request} from '../../utils/request'
import type {TicketSearchAnswer, TicketSearchRequest} from './Model'

export const searchTickets = async (params: TicketSearchRequest, signal?: AbortSignal) => {
    let res = await Request.post<TicketSearchAnswer>('/api/v1/tickets/admin/search', params, {signal})

    return res;
}
