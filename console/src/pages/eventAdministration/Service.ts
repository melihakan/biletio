import { Request } from '../../utils/request'
import type { EventCreateAnswer, EventCreateRequest, EventDeleteAnswer, EventDeleteRequest, EventSearchAnswer, EventSearchRequest, EventUpdateAnswer, EventUpdateRequest } from './Model'

export const searchEvents = async (params: EventSearchRequest, signal?: AbortSignal) => {
  let res = await Request.post<EventSearchAnswer>('/api/v1/events/search', params, { signal })

  return res;
}
export const createEvent = async (params: EventCreateRequest) => {
  let res = await Request.post<EventCreateAnswer>('/api/v1/events/create', params)

  return res;
}
export const updateEvent = async (params: EventUpdateRequest) => {
  let res = await Request.post<EventUpdateAnswer>('/api/v1/events/update', params)

  return res;
}
export const deleteEvent = async (params: EventDeleteRequest) => {
  let res = await Request.post<EventDeleteAnswer>('/api/v1/events/delete', params)

  return res;
}
