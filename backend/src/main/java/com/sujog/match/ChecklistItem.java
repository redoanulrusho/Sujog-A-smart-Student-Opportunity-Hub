package com.sujog.match;

public record ChecklistItem(String label, Status status, String detail) {

    public enum Status {MET, UNMET, UNKNOWN}
}
