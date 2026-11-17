package com.sujog.domain;


import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "student_profiles")
@Getter
@Setter
@NoArgsConstructor
public class StudentProfile {

    @Id
    @Column(name = "user_id")
    private Long userId;

    private String university;

    private String department;

    @Enumerated(EnumType.STRING)
    private EducationLevel level;

    @Column(precision = 3, scale = 2)
    private BigDecimal cgpa;

    @Convert(converter = StringSetConverter.class)
    @Column(nullable = false)
    private Set<String> skills = new LinkedHashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "profile_skills",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "skill_id"))
    private Set<Skill> skillCatalog = new LinkedHashSet<>();

    @Convert(converter = StringSetConverter.class)
    @Column(nullable = false)
    private Set<String> interests = new LinkedHashSet<>();

    private String bio;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public StudentProfile(Long userId) {
        this.userId = userId;
    }
}
