import {Request} from '../../utils/request'
import type {EventSearchAnswer, EventSearchRequest} from './Model'

export const searchEvents = async (params: EventSearchRequest, signal?: AbortSignal) => {
    let res = await Request.post<EventSearchAnswer>('/api/v1/events/search', params, {signal})

    return res;
}
