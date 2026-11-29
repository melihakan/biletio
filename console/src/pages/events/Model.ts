import {PagingContext, SearchAnswer} from '../../models/general'
import type {EventEntity} from '../../models/event'

export class EventSearchRequest {
    pagingContext = new PagingContext()
}

export class EventSearchAnswer extends SearchAnswer {
    events: EventEntity[] = []
}
