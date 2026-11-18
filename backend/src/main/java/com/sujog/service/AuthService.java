package com.sujog.service;

import com.sujog.domain.Role;
import com.sujog.domain.StudentProfile;
import com.sujog.domain.User;
import com.sujog.dto.Dtos.AuthResponse;
import com.sujog.dto.Dtos.LoginRequest;
import com.sujog.dto.Dtos.RegisterRequest;
import com.sujog.dto.Dtos.UserView;
import com.sujog.repository.StudentProfileRepository;
import com.sujog.repository.UserRepository;
import com.sujog.security.JwtService;
import com.sujog.web.error.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository users;
    private final StudentProfileRepository profiles;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final ViewMapper views;

    public AuthService(UserRepository users, StudentProfileRepository profiles, PasswordEncoder encoder,
                       JwtService jwt, ViewMapper views) {
        this.users = users;
        this.profiles = profiles;
        this.encoder = encoder;
        this.jwt = jwt;
        this.views = views;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        Role role = req.role() == Role.CONTRIBUTOR ? Role.CONTRIBUTOR : Role.STUDENT;

        User user = new User();
        user.setEmail(email);
        user.setFullName(req.fullName().trim());
        user.setPasswordHash(encoder.encode(req.password()));
        user.setRole(role);
        users.save(user);
        profiles.save(new StudentProfile(user.getId()));
        return new AuthResponse(jwt.issue(user), views.user(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        User user = users.findByEmailIgnoreCase(req.email().trim())
                .filter(u -> encoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Email or password is not right"));
        if (!user.isEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This account has been suspended");
        }
        return new AuthResponse(jwt.issue(user), views.user(user));
    }

    @Transactional(readOnly = true)
    public UserView me(Long id) {
        return users.findById(id).map(views::user).orElseThrow(() -> ApiException.notFound("Account"));
    }
}
