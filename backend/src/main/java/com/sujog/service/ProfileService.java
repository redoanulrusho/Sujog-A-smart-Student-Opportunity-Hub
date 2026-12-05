package com.sujog.service;

import com.sujog.domain.StudentProfile;
import com.sujog.dto.Dtos.ProfileDto;
import com.sujog.repository.StudentProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Optional;

@Service
public class ProfileService {

    private final StudentProfileRepository profiles;
    private final SkillService skills;

    public ProfileService(StudentProfileRepository profiles, SkillService skills) {
        this.profiles = profiles;
        this.skills = skills;
    }

    @Transactional
    public ProfileDto get(Long userId) {
        return toDto(load(userId));
    }

    @Transactional
    public StudentProfile load(Long userId) {
        return profiles.findById(userId).orElseGet(() -> profiles.save(new StudentProfile(userId)));
    }

    public Optional<StudentProfile> find(Long userId) {
        return userId == null ? Optional.empty() : profiles.findById(userId);
    }

    @Transactional
    public ProfileDto update(Long userId, ProfileDto dto) {
        StudentProfile p = load(userId);
        p.setUniversity(blankToNull(dto.university()));
        p.setDepartment(blankToNull(dto.department()));
        p.setLevel(dto.level());
        p.setCgpa(dto.cgpa());
        p.setSkills(dto.skills() == null ? new LinkedHashSet<>() : new LinkedHashSet<>(dto.skills()));
        p.setInterests(dto.interests() == null ? new LinkedHashSet<>() : new LinkedHashSet<>(dto.interests()));
        p.setBio(blankToNull(dto.bio()));
        p.setUpdatedAt(Instant.now());
        skills.link(p);
        return toDto(profiles.save(p));
    }

    private static ProfileDto toDto(StudentProfile p) {
        return new ProfileDto(p.getUniversity(), p.getDepartment(), p.getLevel(), p.getCgpa(),
                p.getSkills(), p.getInterests(), p.getBio());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
