package com.sujog.service;

import com.sujog.domain.Opportunity;
import com.sujog.domain.Skill;
import com.sujog.domain.StudentProfile;
import com.sujog.dto.Dtos.SkillRequest;
import com.sujog.dto.Dtos.SkillView;
import com.sujog.repository.SkillRepository;
import com.sujog.web.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class SkillService {

    private final SkillRepository skills;

    public SkillService(SkillRepository skills) {
        this.skills = skills;
    }

    @Transactional
    public Set<Skill> resolve(Collection<String> names) {
        Set<Skill> result = new LinkedHashSet<>();
        if (names == null) {
            return result;
        }
        for (String raw : names) {
            String name = clean(raw);
            if (name == null) {
                continue;
            }
            result.add(skills.findByNameIgnoreCase(name).orElseGet(() -> skills.save(new Skill(name))));
        }
        return result;
    }

    @Transactional
    public void link(Opportunity o) {
        o.setSkillCatalog(resolve(o.getRequiredSkills()));
    }

    @Transactional
    public void link(StudentProfile p) {
        p.setSkillCatalog(resolve(p.getSkills()));
    }

    @Transactional(readOnly = true)
    public List<SkillView> list() {
        return skills.findAllByOrderByNameAsc().stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public SkillView get(Long id) {
        return view(find(id));
    }

    @Transactional
    public SkillView create(SkillRequest req) {
        String name = required(req.name());
        if (skills.existsByNameIgnoreCase(name)) {
            throw ApiException.conflict("That skill already exists");
        }
        return view(skills.save(new Skill(name)));
    }

    @Transactional
    public SkillView rename(Long id, SkillRequest req) {
        Skill skill = find(id);
        String name = required(req.name());
        skills.findByNameIgnoreCase(name)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw ApiException.conflict("Another skill already has that name");
                });
        String old = skill.getName();
        for (Opportunity o : skill.getOpportunities()) {
            o.setRequiredSkills(replace(o.getRequiredSkills(), old, name));
        }
        for (StudentProfile p : skill.getProfiles()) {
            p.setSkills(replace(p.getSkills(), old, name));
        }
        skill.setName(name);
        return view(skill);
    }

    @Transactional
    public void delete(Long id) {
        Skill skill = find(id);
        for (Opportunity o : skill.getOpportunities()) {
            o.setRequiredSkills(replace(o.getRequiredSkills(), skill.getName(), null));
            o.getSkillCatalog().remove(skill);
        }
        for (StudentProfile p : skill.getProfiles()) {
            p.setSkills(replace(p.getSkills(), skill.getName(), null));
            p.getSkillCatalog().remove(skill);
        }
        skills.delete(skill);
    }

    private Skill find(Long id) {
        return skills.findById(id).orElseThrow(() -> ApiException.notFound("Skill"));
    }

    private SkillView view(Skill s) {
        return new SkillView(s.getId(), s.getName(),
                skills.countOpportunities(s.getId()), skills.countProfiles(s.getId()));
    }

    static Set<String> replace(Set<String> values, String old, String replacement) {
        Set<String> out = new LinkedHashSet<>();
        for (String v : values) {
            if (v.equalsIgnoreCase(old)) {
                if (replacement != null) {
                    out.add(replacement);
                }
            } else {
                out.add(v);
            }
        }
        return out;
    }

    static String clean(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.replace(',', ' ').strip().replaceAll("\\s+", " ");
        if (s.isEmpty()) {
            return null;
        }
        return s.length() > 80 ? s.substring(0, 80) : s;
    }

    private static String required(String raw) {
        String name = clean(raw);
        if (name == null) {
            throw ApiException.badRequest("Enter a skill name");
        }
        return name;
    }
}
