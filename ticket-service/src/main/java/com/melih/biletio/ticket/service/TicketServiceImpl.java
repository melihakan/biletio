package com.melih.biletio.ticket.service;

import java.util.UUID;

import com.melih.biletio.observability.LogContext;
import com.melih.biletio.ticket.entity.Ticket;
import com.melih.biletio.ticket.messaging.TicketCommandFactory;
import com.melih.biletio.ticket.messaging.TicketOutbox;
import com.melih.biletio.ticket.messaging.TicketPurchaseMessages.CommandType;
import com.melih.biletio.ticket.repository.TicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
class TicketServiceImpl implements TicketService {

    private static final Logger logger = LoggerFactory.getLogger(TicketServiceImpl.class);
    private static final PagingContext DEFAULT_PAGING = new PagingContext(0, 20);

    private final TicketCommandFactory ticketCommandFactory;
    private final LogContext logContext;
    private final TicketRepository ticketRepository;
    private final TicketOutbox ticketOutbox;
    private final TransactionTemplate transactionTemplate;

    public TicketServiceImpl(
            TicketRepository ticketRepository,
            TicketOutbox ticketOutbox,
            TransactionTemplate transactionTemplate,
            LogContext logContext,
            TicketCommandFactory ticketCommandFactory) {
        this.ticketCommandFactory = ticketCommandFactory;
        this.logContext = logContext;
        this.ticketRepository = ticketRepository;
        this.ticketOutbox = ticketOutbox;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public CreateAnswer create(String buyerId, UUID requestKey, CreateRequest request) {
        logContext.user(buyerId);
        try {
            return transactionTemplate.execute(transaction -> {
                int inserted = ticketRepository.insertPendingTicket(
                        buyerId, request.eventId(), requestKey, UUID.randomUUID());
                Ticket ticket = ticketRepository.findRequestedTicket(buyerId, requestKey).orElseThrow();
                logContext.ticket(ticket.getId().toString());

                if (inserted == 1) {
                    ticketOutbox.enqueue(ticketCommandFactory.forTicket(CommandType.RESERVE_CAPACITY, ticket));
                    return new CreateAnswer(Status.ACCEPTED, toView(ticket));
                }
                if (!ticket.getEventId().equals(request.eventId())) {
                    return new CreateAnswer(Status.CONFLICT, null);
                }
                return new CreateAnswer(Status.SUCCESS, toView(ticket));
            });
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new CreateAnswer(Status.FAILURE, null);
        }
    }

    @Override
    public GetAnswer get(String buyerId, GetRequest request) {
        logContext.user(buyerId);
        logContext.ticket(request.ticketId().toString());
        try {
            return ticketRepository.findOwnedTicket(request.ticketId(), buyerId)
                    .map(ticket -> new GetAnswer(Status.SUCCESS, toView(ticket)))
                    .orElseGet(() -> new GetAnswer(Status.NOT_FOUND, null));
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new GetAnswer(Status.FAILURE, null);
        }
    }

    @Override
    public SearchAnswer search(String buyerId, SearchRequest request) {
        try {
            PagingContext paging = request.pagingContext() == null ? DEFAULT_PAGING : request.pagingContext();
            Page<TicketView> tickets = ticketRepository
                    .findOwnedTickets(buyerId, PageRequest.of(paging.page(), paging.size()))
                    .map(this::toView);
            return new SearchAnswer(
                    Status.SUCCESS, tickets.getContent(), tickets.getNumber(), tickets.getSize(), tickets.getTotalElements());
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new SearchAnswer(Status.FAILURE, null, null, null, null);
        }
    }

    @Override
    public AdminSearchAnswer adminSearch(AdminSearchRequest request) {
        try {
            TicketFilter filter = request.filter() == null ? new TicketFilter(null, null, null) : request.filter();
            PagingContext paging = request.pagingContext() == null ? DEFAULT_PAGING : request.pagingContext();
            Page<AdminTicketView> tickets = ticketRepository.searchAllTickets(
                            filter.eventId(), filter.buyerId(), filter.state(), PageRequest.of(paging.page(), paging.size()))
                    .map(ticket -> new AdminTicketView(ticket.getBuyerId(), toView(ticket)));
            return new AdminSearchAnswer(
                    Status.SUCCESS, tickets.getContent(), tickets.getNumber(), tickets.getSize(), tickets.getTotalElements());
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new AdminSearchAnswer(Status.FAILURE, null, null, null, null);
        }
    }

    private TicketView toView(Ticket ticket) {
        return new TicketView(
                ticket.getId(),
                ticket.getEventId(),
                ticket.getState(),
                ticket.getAmountMinor(),
                ticket.getCurrency(),
                ticket.getFailureReason(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt(),
                ticket.getExpiresAt());
    }
}
