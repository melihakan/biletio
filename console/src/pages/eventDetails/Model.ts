import type {EventEntity} from '../../models/event'
import type {TicketEntity} from '../../models/ticket'

export class EventGetRequest {
    eventId = 0
}

export class EventGetAnswer {
    status = '';
    event?: EventEntity
}

export class TicketCreateRequest {
    eventId = 0
}

export class TicketCreateAnswer {
    status = '';
    ticket?: TicketEntity
}
