package com.sujog.web;

import com.sujog.dto.Dtos.SkillRequest;
import com.sujog.dto.Dtos.SkillView;
import com.sujog.service.SkillService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/skills")
public class SkillController {

    private static final String CURATORS = "hasAnyRole('MODERATOR','ADMIN')";

    private final SkillService skills;

    public SkillController(SkillService skills) {
        this.skills = skills;
    }

    @GetMapping
    public List<SkillView> list() {
        return skills.list();
    }

    @GetMapping("/{id:\\d+}")
    public SkillView get(@PathVariable Long id) {
        return skills.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CURATORS)
    public SkillView create(@Valid @RequestBody SkillRequest req) {
        return skills.create(req);
    }

    @PutMapping("/{id:\\d+}")
    @PreAuthorize(CURATORS)
    public SkillView rename(@PathVariable Long id, @Valid @RequestBody SkillRequest req) {
        return skills.rename(id, req);
    }

    @DeleteMapping("/{id:\\d+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(CURATORS)
    public void delete(@PathVariable Long id) {
        skills.delete(id);
    }
}
