package com.sujog.repository;

import com.sujog.domain.ApplicationStatus;
import com.sujog.domain.ModerationStatus;
import com.sujog.domain.SavedOpportunity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SavedOpportunityRepository extends JpaRepository<SavedOpportunity, Long> {

    List<SavedOpportunity> findByUserIdOrderByUpdatedAtDesc(Long userId);

    Optional<SavedOpportunity> findByUserIdAndOpportunityId(Long userId, Long opportunityId);

    List<SavedOpportunity> findByUserIdAndOpportunityIdIn(Long userId, Collection<Long> opportunityIds);

    void deleteByUserIdAndOpportunityId(Long userId, Long opportunityId);

    @Query("""
            select s from SavedOpportunity s join fetch s.opportunity o
            where o.status = :published
              and o.deadline between :from and :to
              and s.status in :statuses
            """)
    List<SavedOpportunity> findDueForReminder(@Param("published") ModerationStatus published,
                                              @Param("from") LocalDate from,
                                              @Param("to") LocalDate to,
                                              @Param("statuses") Collection<ApplicationStatus> statuses);
}
