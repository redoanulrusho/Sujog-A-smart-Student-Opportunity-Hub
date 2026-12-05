package com.sujog.dto;

import com.sujog.domain.ApplicationStatus;
import com.sujog.domain.EducationLevel;
import com.sujog.domain.ModerationStatus;
import com.sujog.domain.NotificationType;
import com.sujog.domain.OpportunityType;
import com.sujog.domain.Role;
import com.sujog.domain.SourceKind;
import com.sujog.match.ChecklistItem;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public final class Dtos {

    private Dtos() {
    }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 72, message = "Use 8 to 72 characters") String password,
            @NotBlank @Size(max = 160) String fullName,
            Role role) {
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record UserView(Long id, String email, String fullName, Role role, boolean enabled) {
    }

    public record AuthResponse(String token, UserView user) {
    }

    public record ProfileDto(
            @Size(max = 200) String university,
            @Size(max = 120) String department,
            EducationLevel level,
            @DecimalMin("0.00") @DecimalMax("5.00") BigDecimal cgpa,
            Set<String> skills,
            Set<String> interests,
            @Size(max = 1000) String bio) {
    }

    public record OpportunityRequest(
            @NotBlank @Size(max = 300) String title,
            @NotBlank @Size(max = 200) String organization,
            @NotNull OpportunityType type,
            @Size(max = 8000) String description,
            @Size(max = 600) String applyUrl,
            @Size(max = 160) String location,
            LocalDate deadline,
            Set<String> tags,
            Set<String> levels,
            Set<String> departments,
            Set<String> requiredSkills,
            @DecimalMin("0.00") @DecimalMax("5.00") BigDecimal minCgpa,
            @Size(max = 8000) String eligibilityNotes,
            SourceKind source) {
    }

    public record CriterionView(String key, String label, double score, double weight) {
    }

    public record MatchView(int score, String band, boolean eligible,
                            List<CriterionView> breakdown, List<ChecklistItem> checklist) {
    }

    public record OpportunityView(
            Long id, String title, String organization, OpportunityType type, String description,
            String applyUrl, String location, LocalDate deadline, Long daysLeft,
            Set<String> tags, Set<String> levels, Set<String> departments, Set<String> requiredSkills,
            BigDecimal minCgpa, String eligibilityNotes,
            ModerationStatus status, Set<String> allowedActions, SourceKind source,
            Long createdById, String createdByName, Instant createdAt, Instant publishedAt,
            MatchView match, ApplicationStatus savedStatus) {
    }

    public record PageView<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
    }

    public record GithubImportRequest(
            @Size(max = 100) String repo,
            @Size(max = 30) String language,
            Integer limit) {
    }

    public record ImportResult(List<OpportunityView> created, int skipped) {
    }

    public record TransitionRequest(@NotNull com.sujog.state.ModerationAction action) {
    }

    public record SaveUpdateRequest(ApplicationStatus status, @Size(max = 2000) String notes) {
    }

    public record SavedView(Long id, OpportunityView opportunity, ApplicationStatus status,
                            String notes, Instant updatedAt) {
    }

    public record NotificationView(Long id, NotificationType type, String title, String body,
                                   String link, boolean read, Instant createdAt) {
    }

    public record NotificationsResponse(List<NotificationView> items, long unread) {
    }

    public record Overview(long open, long closingThisWeek, java.util.Map<OpportunityType, Long> byType) {
    }

    public record RoleUpdateRequest(@NotNull Role role) {
    }

    public record EnabledUpdateRequest(boolean enabled) {
    }

    public record SkillRequest(@NotBlank @Size(max = 80) String name) {
    }

    public record SkillView(Long id, String name, long opportunities, long students) {
    }

    public record AdminStats(long users, long awaitingReview, long verified, long published, long expired) {
    }
}
