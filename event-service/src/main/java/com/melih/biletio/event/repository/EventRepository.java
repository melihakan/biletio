package com.melih.biletio.event.repository;

import java.util.Optional;

import com.melih.biletio.event.entity.CampusEvent;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<CampusEvent, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from CampusEvent e where e.id = :eventId")
    Optional<CampusEvent> lockEvent(@Param("eventId") long eventId);

    @Query("select e from CampusEvent e order by e.startsAt, e.id")
    Page<CampusEvent> searchEvents(Pageable pageable);

    @Query(value = "SELECT EXISTS(SELECT 1 FROM capacity_reservation WHERE event_id = :eventId)", nativeQuery = true)
    boolean hasReservations(@Param("eventId") long eventId);
}
