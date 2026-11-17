package com.sujog.repository;

import com.sujog.domain.Skill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SkillRepository extends JpaRepository<Skill, Long> {

    Optional<Skill> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCase(String name);

    List<Skill> findAllByOrderByNameAsc();

    @Query("select count(o) from Opportunity o join o.skillCatalog s where s.id = :skillId")
    long countOpportunities(@Param("skillId") Long skillId);

    @Query("select count(p) from StudentProfile p join p.skillCatalog s where s.id = :skillId")
    long countProfiles(@Param("skillId") Long skillId);
}
