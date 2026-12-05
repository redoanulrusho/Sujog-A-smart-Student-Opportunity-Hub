package com.sujog.domain;

public enum Role {
    STUDENT, CONTRIBUTOR, MODERATOR, ADMIN;

    public boolean canModerate() {
        return this == MODERATOR || this == ADMIN;
    }

    public boolean canContribute() {
        return this != STUDENT;
    }
}
