import {PagingContext, SearchAnswer} from '../../models/general'
import type {TicketEntity} from '../../models/ticket'

export class TicketSearchRequest {
    pagingContext = new PagingContext()
}

export class TicketSearchAnswer extends SearchAnswer {
    tickets: TicketEntity[] = []
}
