import { PagingContext, SearchAnswer } from '../../models/general'
import type { EventEntity } from '../../models/event'
import type { Dayjs } from 'dayjs'

export class EventSearchRequest { pagingContext = new PagingContext() }
export class EventSearchAnswer extends SearchAnswer { events: EventEntity[] = [] }
export class EventCreateRequest {
  title = ''
  location = ''
  startsAt = ''
  capacity = 1
  amountMinor = 0
  currency = 'TRY'
}
export class EventCreateAnswer { status = ''; event?: EventEntity }
export class EventUpdateRequest { eventId = 0; event = new EventCreateRequest() }
export class EventUpdateAnswer { status = ''; event?: EventEntity }
export class EventDeleteRequest { eventId = 0 }
export class EventDeleteAnswer { status = '' }

export interface EventFormValues {
  title: string
  location: string
  startsAt: Dayjs
  capacity: number
  price: number
  currency: string
}
