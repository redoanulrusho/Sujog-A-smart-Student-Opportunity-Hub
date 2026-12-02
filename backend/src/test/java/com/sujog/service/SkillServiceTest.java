package com.sujog.service;

import com.sujog.domain.Opportunity;
import com.sujog.domain.Skill;
import com.sujog.domain.StudentProfile;
import com.sujog.dto.Dtos.SkillRequest;
import com.sujog.dto.Dtos.SkillView;
import com.sujog.repository.SkillRepository;
import com.sujog.web.error.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SkillServiceTest {

    @Mock SkillRepository repo;
    @InjectMocks SkillService skills;

    @Test
    void resolveReusesExistingSkillsAndCreatesMissingOnes() {
        Skill java = skill(1L, "Java");
        when(repo.findByNameIgnoreCase("java")).thenReturn(Optional.of(java));
        when(repo.findByNameIgnoreCase("Rust")).thenReturn(Optional.empty());
        when(repo.save(any(Skill.class))).thenAnswer(inv -> inv.getArgument(0));

        Set<Skill> result = skills.resolve(List.of("java", "Rust"));

        assertThat(result).extracting(Skill::getName).containsExactly("Java", "Rust");
        verify(repo, times(1)).save(any(Skill.class));
    }

    @Test
    void resolveSkipsBlankNamesAndTrimsWhitespace() {
        when(repo.findByNameIgnoreCase("Spring Boot")).thenReturn(Optional.empty());
        when(repo.save(any(Skill.class))).thenAnswer(inv -> inv.getArgument(0));

        Set<Skill> result = skills.resolve(List.of("  ", "  Spring   Boot ", ""));

        assertThat(result).extracting(Skill::getName).containsExactly("Spring Boot");
    }

    @Test
    void linkSetsTheManyToManyFromTheOpportunitysSkillText() {
        Opportunity o = new Opportunity();
        o.setRequiredSkills(new LinkedHashSet<>(List.of("SQL")));
        when(repo.findByNameIgnoreCase("SQL")).thenReturn(Optional.of(skill(3L, "SQL")));

        skills.link(o);

        assertThat(o.getSkillCatalog()).extracting(Skill::getName).containsExactly("SQL");
    }

    @Test
    void createRejectsDuplicateNameIgnoringCase() {
        when(repo.existsByNameIgnoreCase("java")).thenReturn(true);

        assertThatThrownBy(() -> skills.create(new SkillRequest("java")))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.CONFLICT);
        verify(repo, never()).save(any());
    }

    @Test
    void createRejectsBlankName() {
        assertThatThrownBy(() -> skills.create(new SkillRequest("   ")))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void getUnknownSkillIsNotFound() {
        when(repo.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> skills.get(99L))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void renameUpdatesTheTextOnEveryLinkedListingAndProfile() {
        Skill js = skill(5L, "JS");
        Opportunity o = new Opportunity();
        o.setRequiredSkills(new LinkedHashSet<>(List.of("js", "CSS")));
        StudentProfile p = new StudentProfile(7L);
        p.setSkills(new LinkedHashSet<>(List.of("JS")));
        js.getOpportunities().add(o);
        js.getProfiles().add(p);
        when(repo.findById(5L)).thenReturn(Optional.of(js));
        when(repo.findByNameIgnoreCase("JavaScript")).thenReturn(Optional.empty());

        SkillView view = skills.rename(5L, new SkillRequest("JavaScript"));

        assertThat(view.name()).isEqualTo("JavaScript");
        assertThat(o.getRequiredSkills()).containsExactly("JavaScript", "CSS");
        assertThat(p.getSkills()).containsExactly("JavaScript");
    }

    @Test
    void renameToAnotherSkillsNameIsAConflict() {
        when(repo.findById(5L)).thenReturn(Optional.of(skill(5L, "JS")));
        when(repo.findByNameIgnoreCase("Java")).thenReturn(Optional.of(skill(1L, "Java")));

        assertThatThrownBy(() -> skills.rename(5L, new SkillRequest("Java")))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void deleteRemovesTheSkillFromListingsAndProfiles() {
        Skill go = skill(9L, "Go");
        Opportunity o = new Opportunity();
        o.setRequiredSkills(new LinkedHashSet<>(List.of("Go", "Docker")));
        o.getSkillCatalog().add(go);
        go.getOpportunities().add(o);
        when(repo.findById(9L)).thenReturn(Optional.of(go));

        skills.delete(9L);

        assertThat(o.getRequiredSkills()).containsExactly("Docker");
        assertThat(o.getSkillCatalog()).isEmpty();
        verify(repo).delete(go);
    }

    private static Skill skill(Long id, String name) {
        Skill s = new Skill(name);
        s.setId(id);
        return s;
    }
}
