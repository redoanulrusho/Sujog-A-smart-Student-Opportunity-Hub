package com.sujog.ingestion;

import com.sujog.domain.OpportunityType;
import com.sujog.domain.SourceKind;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Getter
@Setter
public class OpportunityDraft {

    private String title = "";
    private String organization = "";
    private OpportunityType type = OpportunityType.SCHOLARSHIP;
    private String description = "";
    private String applyUrl;
    private String location;
    private LocalDate deadline;
    private Set<String> tags = new LinkedHashSet<>();
    private Set<String> levels = new LinkedHashSet<>();
    private Set<String> departments = new LinkedHashSet<>();
    private Set<String> requiredSkills = new LinkedHashSet<>();
    private BigDecimal minCgpa;
    private String eligibilityNotes = "";
    private SourceKind source = SourceKind.MANUAL;
    private String externalId;

    private Map<String, Boolean> detected = new LinkedHashMap<>();
    private List<String> warnings = new ArrayList<>();
    private String rawText;
}
