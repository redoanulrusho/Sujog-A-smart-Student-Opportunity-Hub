package com.sujog.service;

import com.sujog.domain.ApplicationStatus;
import com.sujog.domain.ModerationStatus;
import com.sujog.domain.Opportunity;
import com.sujog.domain.SavedOpportunity;
import com.sujog.domain.StudentProfile;
import com.sujog.dto.Dtos.SaveUpdateRequest;
import com.sujog.dto.Dtos.SavedView;
import com.sujog.repository.OpportunityRepository;
import com.sujog.repository.SavedOpportunityRepository;
import com.sujog.web.error.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SavedServiceTest {

    @Mock SavedOpportunityRepository saved;
    @Mock OpportunityRepository opportunities;
    @Mock ProfileService profiles;
    @Mock ViewMapper views;
    @InjectMocks SavedService service;

    @Test
    void savingAPublishedListingStartsAsSaved() {
        Opportunity o = listing(ModerationStatus.PUBLISHED);
        when(saved.findByUserIdAndOpportunityId(4L, 1L)).thenReturn(Optional.empty());
        when(opportunities.findById(1L)).thenReturn(Optional.of(o));
        when(saved.save(any(SavedOpportunity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(profiles.load(4L)).thenReturn(new StudentProfile(4L));

        SavedView view = service.save(4L, 1L);

        assertThat(view.status()).isEqualTo(ApplicationStatus.SAVED);
    }

    @Test
    void savingTwiceReturnsTheExistingEntry() {
        SavedOpportunity existing = entry(ApplicationStatus.APPLIED);
        when(saved.findByUserIdAndOpportunityId(4L, 1L)).thenReturn(Optional.of(existing));
        when(profiles.load(4L)).thenReturn(new StudentProfile(4L));

        SavedView view = service.save(4L, 1L);

        assertThat(view.status()).isEqualTo(ApplicationStatus.APPLIED);
        verify(saved, never()).save(any());
    }

    @Test
    void cannotSaveAListingThatIsNotPublished() {
        when(saved.findByUserIdAndOpportunityId(4L, 1L)).thenReturn(Optional.empty());
        when(opportunities.findById(1L)).thenReturn(Optional.of(listing(ModerationStatus.SUBMITTED)));

        assertThatThrownBy(() -> service.save(4L, 1L))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void updateChangesStatusAndClearsBlankNotes() {
        SavedOpportunity s = entry(ApplicationStatus.SAVED);
        s.setNotes("old");
        when(saved.findByUserIdAndOpportunityId(4L, 1L)).thenReturn(Optional.of(s));
        when(saved.save(s)).thenReturn(s);
        when(profiles.load(4L)).thenReturn(new StudentProfile(4L));

        service.update(4L, 1L, new SaveUpdateRequest(ApplicationStatus.INTERVIEW, "  "));

        assertThat(s.getStatus()).isEqualTo(ApplicationStatus.INTERVIEW);
        assertThat(s.getNotes()).isNull();
    }

    @Test
    void updatingSomethingNotSavedIsNotFound() {
        when(saved.findByUserIdAndOpportunityId(4L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(4L, 1L, new SaveUpdateRequest(ApplicationStatus.APPLIED, null)))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private static Opportunity listing(ModerationStatus status) {
        Opportunity o = new Opportunity();
        o.setId(1L);
        o.setStatus(status);
        return o;
    }

    private static SavedOpportunity entry(ApplicationStatus status) {
        SavedOpportunity s = new SavedOpportunity();
        s.setUserId(4L);
        s.setOpportunity(listing(ModerationStatus.PUBLISHED));
        s.setStatus(status);
        return s;
    }
}
