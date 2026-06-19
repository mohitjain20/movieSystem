package com.moviebooking.show.repository;

import com.moviebooking.show.model.ShowSeat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ShowSeatRepository extends JpaRepository<ShowSeat, Long> {
    List<ShowSeat> findByShowId(Long showId);
    List<ShowSeat> findByIdInAndShowId(List<Long> ids, Long showId);

    @Modifying
    @Query("UPDATE ShowSeat s SET s.status = 'AVAILABLE', s.heldByUser = null, s.holdExpiresAt = null " +
           "WHERE s.status = 'HELD' AND s.holdExpiresAt < :now")
    int releaseExpiredHolds(@Param("now") LocalDateTime now);
}
