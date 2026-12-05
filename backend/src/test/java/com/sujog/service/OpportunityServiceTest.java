package com.sujog.service;

import com.sujog.domain.ModerationStatus;
import com.sujog.domain.Opportunity;
import com.sujog.domain.OpportunityType;
import com.sujog.domain.Role;
import com.sujog.domain.User;
import com.sujog.dto.Dtos.OpportunityRequest;
import com.sujog.event.OpportunitySubmitted;
import com.sujog.repository.OpportunityRepository;
import com.sujog.repository.SavedOpportunityRepository;
import com.sujog.repository.UserRepository;
import com.sujog.security.AuthUser;
import com.sujog.web.error.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OpportunityServiceTest {

    @Mock OpportunityRepository opportunities;
    @Mock SavedOpportunityRepository saved;
    @Mock UserRepository users;
    @Mock ProfileService profiles;
    @Mock ViewMapper views;
    @Mock ApplicationEventPublisher events;
    @Mock SkillService skills;

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC);
    private OpportunityService service;

    private final AuthUser contributor = new AuthUser(10L, "c@b.com", Role.CONTRIBUTOR);
    private final AuthUser otherContributor = new AuthUser(11L, "o@b.com", Role.CONTRIBUTOR);
    private final AuthUser moderator = new AuthUser(20L, "m@b.com", Role.MODERATOR);

    @BeforeEach
    void setUp() {
        service = new OpportunityService(opportunities, saved, users, profiles, views, events, clock, skills);
    }

    @Test
    void createStartsAsSubmittedLinksSkillsAndAnnouncesIt() {
        when(users.getReferenceById(10L)).thenReturn(user(10L));

        service.create(request(LocalDate.parse("2026-12-20"), "https://example.org/apply"), contributor);

        ArgumentCaptor<Opportunity> captor = ArgumentCaptor.forClass(Opportunity.class);
        verify(opportunities).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(ModerationStatus.SUBMITTED);
        verify(skills).link(captor.getValue());
        verify(events).publishEvent(any(OpportunitySubmitted.class));
    }

    @Test
    void createRejectsAPastDeadline() {
        assertThatThrownBy(() -> service.create(request(LocalDate.parse("2026-11-01"), null), contributor))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(opportunities, never()).save(any());
    }

    @Test
    void createRejectsANonHttpApplyLink() {
        assertThatThrownBy(() -> service.create(request(null, "javascript:alert(1)"), contributor))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("http");
    }

    @Test
    void contributorCanDeleteOwnListingWhileSubmitted() {
        Opportunity o = listing(1L, 10L, ModerationStatus.SUBMITTED);
        when(opportunities.findById(1L)).thenReturn(Optional.of(o));

        service.delete(1L, contributor);

        verify(opportunities).delete(o);
    }

    @Test
    void contributorCannotDeleteOwnListingAfterReview() {
        when(opportunities.findById(1L)).thenReturn(Optional.of(listing(1L, 10L, ModerationStatus.PUBLISHED)));

        assertThatThrownBy(() -> service.delete(1L, contributor))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(opportunities, never()).delete(any(Opportunity.class));
    }

    @Test
    void contributorCannotDeleteSomeoneElsesListing() {
        when(opportunities.findById(1L)).thenReturn(Optional.of(listing(1L, 10L, ModerationStatus.SUBMITTED)));

        assertThatThrownBy(() -> service.delete(1L, otherContributor))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void moderatorCanDeleteAnyListing() {
        Opportunity o = listing(1L, 10L, ModerationStatus.PUBLISHED);
        when(opportunities.findById(1L)).thenReturn(Optional.of(o));

        service.delete(1L, moderator);

        verify(opportunities).delete(o);
    }

    @Test
    void deletingAMissingListingIsNotFound() {
        when(opportunities.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(404L, moderator))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void unpublishedListingIsHiddenFromThepublic() {
        when(opportunities.findById(1L)).thenReturn(Optional.of(listing(1L, 10L, ModerationStatus.SUBMITTED)));

        assertThatThrownBy(() -> service.get(1L, null))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private static OpportunityRequest request(LocalDate deadline, String url) {
        return new OpportunityRequest("Backend Intern", "Acme", OpportunityType.INTERNSHIP, "desc", url, "Khulna",
                deadline, Set.of("java"), Set.of("UNDERGRADUATE"), Set.of("CSE"), Set.of("Java", "SQL"),
                null, "", null);
    }

    private static Opportunity listing(Long id, Long ownerId, ModerationStatus status) {
        Opportunity o = new Opportunity();
        o.setId(id);
        o.setTitle("T");
        o.setOrganization("O");
        o.setType(OpportunityType.INTERNSHIP);
        o.setStatus(status);
        o.setCreatedBy(user(ownerId));
        return o;
    }

    private static User user(Long id) {
        User u = new User();
        u.setId(id);
        return u;
    }
}
