package com.sujog.repository;

import com.sujog.domain.ModerationStatus;
import com.sujog.domain.Opportunity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface OpportunityRepository extends JpaRepository<Opportunity, Long> {

    @Query(value = """
            SELECT o.* FROM opportunities o
            WHERE o.status = 'PUBLISHED'
              AND (o.deadline IS NULL OR o.deadline >= CAST(:today AS date))
              AND (CAST(:type AS text) IS NULL OR o.type = CAST(:type AS text))
              AND (CAST(:q AS text) IS NULL
                   OR o.search_vector @@ websearch_to_tsquery('english', CAST(:q AS text))
                   OR (CAST(:t1 AS text) IS NOT NULL
                       AND o.search_text LIKE CAST(:t1 AS text)
                       AND (CAST(:t2 AS text) IS NULL OR o.search_text LIKE CAST(:t2 AS text))
                       AND (CAST(:t3 AS text) IS NULL OR o.search_text LIKE CAST(:t3 AS text))))
            ORDER BY CASE WHEN CAST(:q AS text) IS NULL THEN 0
                          ELSE ts_rank(o.search_vector, websearch_to_tsquery('english', CAST(:q AS text))) END DESC,
                     o.deadline ASC NULLS LAST, o.id DESC
            """,
            countQuery = """
                    SELECT count(*) FROM opportunities o
                    WHERE o.status = 'PUBLISHED'
                      AND (o.deadline IS NULL OR o.deadline >= CAST(:today AS date))
                      AND (CAST(:type AS text) IS NULL OR o.type = CAST(:type AS text))
                      AND (CAST(:q AS text) IS NULL
                           OR o.search_vector @@ websearch_to_tsquery('english', CAST(:q AS text))
                           OR (CAST(:t1 AS text) IS NOT NULL
                               AND o.search_text LIKE CAST(:t1 AS text)
                               AND (CAST(:t2 AS text) IS NULL OR o.search_text LIKE CAST(:t2 AS text))
                               AND (CAST(:t3 AS text) IS NULL OR o.search_text LIKE CAST(:t3 AS text))))
                    """,
            nativeQuery = true)
    Page<Opportunity> search(@Param("q") String q,
                             @Param("t1") String t1,
                             @Param("t2") String t2,
                             @Param("t3") String t3,
                             @Param("type") String type,
                             @Param("today") LocalDate today,
                             Pageable pageable);

    Page<Opportunity> findByStatusOrderByCreatedAtDesc(ModerationStatus status, Pageable pageable);

    List<Opportunity> findByStatusAndDeadlineBefore(ModerationStatus status, LocalDate date);

    List<Opportunity> findByStatusAndDeadlineBetweenOrderByDeadlineAsc(
            ModerationStatus status, LocalDate from, LocalDate to, Pageable pageable);

    List<Opportunity> findByCreatedByIdOrderByCreatedAtDesc(Long userId);

    boolean existsByExternalId(String externalId);

    long countByStatus(ModerationStatus status);

    @Query("select o.type, count(o) from Opportunity o where o.status = :status "
            + "and (o.deadline is null or o.deadline >= :today) group by o.type")
    List<Object[]> countOpenByType(@Param("status") ModerationStatus status, @Param("today") LocalDate today);
}
