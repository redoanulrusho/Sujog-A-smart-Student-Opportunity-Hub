package com.sujog.service;

import com.sujog.domain.EducationLevel;
import com.sujog.domain.StudentProfile;
import com.sujog.dto.Dtos.ProfileDto;
import com.sujog.repository.StudentProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock StudentProfileRepository profiles;
    @Mock SkillService skills;
    @InjectMocks ProfileService service;

    @Test
    void updateStoresFieldsTurnsBlanksIntoNullAndLinksSkills() {
        StudentProfile p = new StudentProfile(4L);
        when(profiles.findById(4L)).thenReturn(Optional.of(p));
        when(profiles.save(any(StudentProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        ProfileDto out = service.update(4L, new ProfileDto("  KUET ", "  ", EducationLevel.UNDERGRADUATE,
                new BigDecimal("3.70"), Set.of("Java"), null, ""));

        assertThat(out.university()).isEqualTo("KUET");
        assertThat(out.department()).isNull();
        assertThat(out.bio()).isNull();
        assertThat(out.interests()).isEmpty();
        verify(skills).link(p);
    }

    @Test
    void loadCreatesAnEmptyProfileWhenNoneExists() {
        when(profiles.findById(8L)).thenReturn(Optional.empty());
        when(profiles.save(any(StudentProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        StudentProfile p = service.load(8L);

        assertThat(p.getUserId()).isEqualTo(8L);
        assertThat(p.getSkills()).isEmpty();
    }
}
