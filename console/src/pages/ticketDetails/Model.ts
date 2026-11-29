import type {TicketEntity} from '../../models/ticket'

export class TicketGetRequest {
    ticketId = 0
}

export class TicketGetAnswer {
    status = '';
    ticket?: TicketEntity
}
