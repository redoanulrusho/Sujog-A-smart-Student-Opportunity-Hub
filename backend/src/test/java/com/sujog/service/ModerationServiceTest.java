package com.sujog.service;

import com.sujog.domain.ModerationStatus;
import com.sujog.domain.Opportunity;
import com.sujog.domain.Role;
import com.sujog.event.OpportunityPublished;
import com.sujog.event.OpportunityStatusChanged;
import com.sujog.repository.OpportunityRepository;
import com.sujog.security.AuthUser;
import com.sujog.state.IllegalTransitionException;
import com.sujog.state.ModerationAction;
import com.sujog.web.error.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ModerationServiceTest {

    @Mock OpportunityRepository opportunities;
    @Mock ViewMapper views;
    @Mock ApplicationEventPublisher events;

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC);
    private final AuthUser moderator = new AuthUser(20L, "m@b.com", Role.MODERATOR);
    private ModerationService service;

    @BeforeEach
    void setUp() {
        service = new ModerationService(opportunities, views, events, clock);
    }

    @Test
    void verifyMovesSubmittedToVerified() {
        Opportunity o = listing(ModerationStatus.SUBMITTED, null);
        when(opportunities.findById(1L)).thenReturn(Optional.of(o));

        service.transition(1L, ModerationAction.VERIFY, moderator);

        assertThat(o.getStatus()).isEqualTo(ModerationStatus.VERIFIED);
        verify(events).publishEvent(any(OpportunityStatusChanged.class));
        verify(events, never()).publishEvent(any(OpportunityPublished.class));
    }

    @Test
    void publishSetsPublishedTimeAndAnnouncesIt() {
        Opportunity o = listing(ModerationStatus.VERIFIED, LocalDate.parse("2026-12-30"));
        when(opportunities.findById(1L)).thenReturn(Optional.of(o));

        service.transition(1L, ModerationAction.PUBLISH, moderator);

        assertThat(o.getStatus()).isEqualTo(ModerationStatus.PUBLISHED);
        assertThat(o.getPublishedAt()).isEqualTo(Instant.parse("2026-12-01T00:00:00Z"));
        verify(events).publishEvent(any(OpportunityPublished.class));
    }

    @Test
    void cannotPublishBeforeVerifying() {
        when(opportunities.findById(1L)).thenReturn(Optional.of(listing(ModerationStatus.SUBMITTED, null)));

        assertThatThrownBy(() -> service.transition(1L, ModerationAction.PUBLISH, moderator))
                .isInstanceOf(IllegalTransitionException.class);
        verify(opportunities, never()).save(any());
    }

    @Test
    void cannotPublishAfterTheDeadline() {
        when(opportunities.findById(1L)).thenReturn(Optional.of(
                listing(ModerationStatus.VERIFIED, LocalDate.parse("2026-11-15"))));

        assertThatThrownBy(() -> service.transition(1L, ModerationAction.PUBLISH, moderator))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void systemExpiryIgnoresListingsThatAreAlreadyExpired() {
        Opportunity o = listing(ModerationStatus.EXPIRED, null);
        when(opportunities.findById(1L)).thenReturn(Optional.of(o));

        service.expireBySystem(1L);

        verify(opportunities, never()).save(any());
    }

    private static Opportunity listing(ModerationStatus status, LocalDate deadline) {
        Opportunity o = new Opportunity();
        o.setId(1L);
        o.setTitle("T");
        o.setOrganization("O");
        o.setStatus(status);
        o.setDeadline(deadline);
        return o;
    }
}
