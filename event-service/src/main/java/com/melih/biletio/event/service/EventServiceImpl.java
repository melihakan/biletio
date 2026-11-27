package com.melih.biletio.event.service;

import com.melih.biletio.event.entity.CampusEvent;
import com.melih.biletio.event.repository.EventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
class EventServiceImpl implements EventService {

    private static final Logger logger = LoggerFactory.getLogger(EventServiceImpl.class);

    private final EventRepository eventRepository;
    private final TransactionTemplate transactionTemplate;

    EventServiceImpl(EventRepository eventRepository, TransactionTemplate transactionTemplate) {
        this.eventRepository = eventRepository;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public CreateAnswer create(CreateRequest request) {
        try {
            return transactionTemplate.execute(transaction -> {
                CampusEvent event = new CampusEvent()
                        .setTitle(request.title().strip())
                        .setLocation(request.location().strip())
                        .setStartsAt(request.startsAt())
                        .setCapacity(request.capacity())
                        .setAmountMinor(request.amountMinor())
                        .setCurrency(request.currency());
                return new CreateAnswer(Status.SUCCESS, toView(eventRepository.save(event)));
            });
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new CreateAnswer(Status.FAILURE, null);
        }
    }

    @Override
    public GetAnswer get(GetRequest request) {
        try {
            return eventRepository.findById(request.eventId())
                    .map(event -> new GetAnswer(Status.SUCCESS, toView(event)))
                    .orElseGet(() -> new GetAnswer(Status.NOT_FOUND, null));
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new GetAnswer(Status.FAILURE, null);
        }
    }

    @Override
    public GetV2Answer getV2(GetRequest request) {
        GetAnswer answer = get(request);
        if (answer.event() == null) {
            return new GetV2Answer(answer.status(), null);
        }
        EventView event = answer.event();
        return new GetV2Answer(answer.status(), new EventV2View(
                event.id(), event.title(), event.location(), event.startsAt(),
                event.capacity(), event.availableCapacity(), new Price(event.amountMinor(), event.currency())));
    }

    @Override
    public UpdateAnswer update(UpdateRequest request) {
        try {
            return transactionTemplate.execute(transaction -> {
                CampusEvent event = eventRepository.lockEvent(request.eventId()).orElse(null);
                if (event == null) {
                    return new UpdateAnswer(Status.NOT_FOUND, null);
                }
                if (request.event().capacity() < event.getReservedCount()) {
                    return new UpdateAnswer(Status.CONFLICT, null);
                }
                CreateRequest changes = request.event();
                event.setTitle(changes.title().strip())
                        .setLocation(changes.location().strip())
                        .setStartsAt(changes.startsAt())
                        .setCapacity(changes.capacity())
                        .setAmountMinor(changes.amountMinor())
                        .setCurrency(changes.currency());
                return new UpdateAnswer(Status.SUCCESS, toView(event));
            });
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new UpdateAnswer(Status.FAILURE, null);
        }
    }

    @Override
    public DeleteAnswer delete(DeleteRequest request) {
        try {
            return transactionTemplate.execute(transaction -> {
                CampusEvent event = eventRepository.lockEvent(request.eventId()).orElse(null);
                if (event == null) {
                    return new DeleteAnswer(Status.NOT_FOUND);
                }
                if (eventRepository.hasReservations(event.getId())) {
                    return new DeleteAnswer(Status.CONFLICT);
                }
                eventRepository.delete(event);
                return new DeleteAnswer(Status.SUCCESS);
            });
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new DeleteAnswer(Status.FAILURE);
        }
    }

    @Override
    public SearchAnswer search(SearchRequest request) {
        try {
            PagingContext paging = request.pagingContext() == null ? new PagingContext(0, 20) : request.pagingContext();
            Page<EventView> events = eventRepository.searchEvents(PageRequest.of(paging.page(), paging.size()))
                    .map(this::toView);
            return new SearchAnswer(
                    Status.SUCCESS, events.getContent(), events.getNumber(), events.getSize(), events.getTotalElements());
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new SearchAnswer(Status.FAILURE, null, null, null, null);
        }
    }

    private EventView toView(CampusEvent event) {
        return new EventView(
                event.getId(), event.getTitle(), event.getLocation(), event.getStartsAt(),
                event.getCapacity(), event.getCapacity() - event.getReservedCount(),
                event.getAmountMinor(), event.getCurrency());
    }
}
