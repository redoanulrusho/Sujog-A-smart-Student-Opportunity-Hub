package com.sujog.domain;

import java.util.List;

public enum ApplicationStatus {
    SAVED, PLANNING, APPLIED, INTERVIEW, ACCEPTED, DECLINED;

    public static final List<ApplicationStatus> PENDING = List.of(SAVED, PLANNING);
}
