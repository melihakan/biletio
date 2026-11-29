import {PagingContext, SearchAnswer} from '../../models/general'
import {TicketEntity} from '../../models/ticket'
import type {TicketState} from '../../models/ticket'

export class TicketFilter {
    eventId?: number;
    buyerId?: string;
    state?: TicketState
}

export class AdminTicketEntity {
    buyerId = '';
    ticket = new TicketEntity()
}

export class TicketSearchRequest {
    filter = new TicketFilter();
    pagingContext = new PagingContext()
}

export class TicketSearchAnswer extends SearchAnswer {
    tickets: AdminTicketEntity[] = []
}
