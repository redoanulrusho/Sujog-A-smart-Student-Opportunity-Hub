package com.sujog.domain;


import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "opportunities")
@Getter
@Setter
@NoArgsConstructor
public class Opportunity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(nullable = false, length = 200)
    private String organization;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OpportunityType type;

    @Column(nullable = false)
    private String description = "";

    @Column(name = "apply_url", length = 600)
    private String applyUrl;

    private String location;

    private LocalDate deadline;

    @Convert(converter = StringSetConverter.class)
    @Column(nullable = false)
    private Set<String> tags = new LinkedHashSet<>();

    @Convert(converter = StringSetConverter.class)
    @Column(nullable = false)
    private Set<String> levels = new LinkedHashSet<>();

    @Convert(converter = StringSetConverter.class)
    @Column(nullable = false)
    private Set<String> departments = new LinkedHashSet<>();

    @Convert(converter = StringSetConverter.class)
    @Column(name = "required_skills", nullable = false)
    private Set<String> requiredSkills = new LinkedHashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "opportunity_skills",
            joinColumns = @JoinColumn(name = "opportunity_id"),
            inverseJoinColumns = @JoinColumn(name = "skill_id"))
    private Set<Skill> skillCatalog = new LinkedHashSet<>();

    @Column(name = "min_cgpa", precision = 3, scale = 2)
    private BigDecimal minCgpa;

    @Column(name = "eligibility_notes", nullable = false)
    private String eligibilityNotes = "";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ModerationStatus status = ModerationStatus.SUBMITTED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SourceKind source = SourceKind.MANUAL;

    @Column(name = "external_id")
    private String externalId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(name = "published_at")
    private Instant publishedAt;

    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }
}
