package com.sujog.service;

import com.sujog.domain.ModerationStatus;
import com.sujog.domain.Role;
import com.sujog.domain.User;
import com.sujog.dto.Dtos.AdminStats;
import com.sujog.dto.Dtos.PageView;
import com.sujog.dto.Dtos.UserView;
import com.sujog.repository.OpportunityRepository;
import com.sujog.repository.UserRepository;
import com.sujog.security.AuthUser;
import com.sujog.web.error.ApiException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    private final UserRepository users;
    private final OpportunityRepository opportunities;
    private final ViewMapper views;

    public AdminService(UserRepository users, OpportunityRepository opportunities, ViewMapper views) {
        this.users = users;
        this.opportunities = opportunities;
        this.views = views;
    }

    @Transactional(readOnly = true)
    public PageView<UserView> users(int page, int size) {
        Page<User> result = users.findAll(PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by("createdAt").descending()));
        return new PageView<>(result.getContent().stream().map(views::user).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional
    public UserView changeRole(Long id, Role role, AuthUser actor) {
        if (id.equals(actor.id())) {
            throw ApiException.badRequest("You cannot change your own role");
        }
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
        u.setRole(role);
        return views.user(u);
    }

    @Transactional
    public UserView setEnabled(Long id, boolean enabled, AuthUser actor) {
        if (id.equals(actor.id())) {
            throw ApiException.badRequest("You cannot suspend your own account");
        }
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
        u.setEnabled(enabled);
        return views.user(u);
    }

    @Transactional(readOnly = true)
    public AdminStats stats() {
        return new AdminStats(users.count(),
                opportunities.countByStatus(ModerationStatus.SUBMITTED),
                opportunities.countByStatus(ModerationStatus.VERIFIED),
                opportunities.countByStatus(ModerationStatus.PUBLISHED),
                opportunities.countByStatus(ModerationStatus.EXPIRED));
    }
}
