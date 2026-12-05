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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository users;
    @Mock StudentProfileRepository profiles;
    @Mock PasswordEncoder encoder;
    @Mock JwtService jwt;
    @Mock ViewMapper views;
    @InjectMocks AuthService auth;

    @Test
    void registerHashesPasswordNormalisesEmailAndCreatesProfile() {
        when(users.existsByEmailIgnoreCase("new@kuet.ac.bd")).thenReturn(false);
        when(encoder.encode("secret123")).thenReturn("hashed");
        when(jwt.issue(any())).thenReturn("token");

        AuthResponse res = auth.register(new RegisterRequest("  New@KUET.ac.bd ", "secret123", "New Student", null));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("new@kuet.ac.bd");
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("hashed");
        assertThat(saved.getValue().getRole()).isEqualTo(Role.STUDENT);
        verify(profiles).save(any(StudentProfile.class));
        assertThat(res.token()).isEqualTo("token");
    }

    @Test
    void registerCannotSelfAssignModeratorOrAdmin() {
        when(users.existsByEmailIgnoreCase(any())).thenReturn(false);
        when(encoder.encode(any())).thenReturn("hashed");

        auth.register(new RegisterRequest("a@b.com", "secret123", "A", Role.ADMIN));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().getRole()).isEqualTo(Role.STUDENT);
    }

    @Test
    void registerAllowsContributorRole() {
        when(users.existsByEmailIgnoreCase(any())).thenReturn(false);
        when(encoder.encode(any())).thenReturn("hashed");

        auth.register(new RegisterRequest("c@b.com", "secret123", "C", Role.CONTRIBUTOR));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().getRole()).isEqualTo(Role.CONTRIBUTOR);
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(users.existsByEmailIgnoreCase("taken@b.com")).thenReturn(true);

        assertThatThrownBy(() -> auth.register(new RegisterRequest("taken@b.com", "secret123", "T", null)))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.CONFLICT);
        verify(users, never()).save(any());
    }

    @Test
    void loginWithCorrectPasswordReturnsToken() {
        User u = user(true);
        when(users.findByEmailIgnoreCase("s@b.com")).thenReturn(Optional.of(u));
        when(encoder.matches("secret123", "hashed")).thenReturn(true);
        when(jwt.issue(u)).thenReturn("token");
        when(views.user(u)).thenReturn(new UserView(1L, "s@b.com", "S", Role.STUDENT, true));

        AuthResponse res = auth.login(new LoginRequest("s@b.com", "secret123"));

        assertThat(res.token()).isEqualTo("token");
        assertThat(res.user().email()).isEqualTo("s@b.com");
    }

    @Test
    void loginWithWrongPasswordIsUnauthorized() {
        when(users.findByEmailIgnoreCase("s@b.com")).thenReturn(Optional.of(user(true)));
        when(encoder.matches("wrong", "hashed")).thenReturn(false);

        assertThatThrownBy(() -> auth.login(new LoginRequest("s@b.com", "wrong")))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void loginOfSuspendedAccountIsForbidden() {
        when(users.findByEmailIgnoreCase("s@b.com")).thenReturn(Optional.of(user(false)));
        when(encoder.matches("secret123", "hashed")).thenReturn(true);

        assertThatThrownBy(() -> auth.login(new LoginRequest("s@b.com", "secret123")))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private static User user(boolean enabled) {
        User u = new User();
        u.setId(1L);
        u.setEmail("s@b.com");
        u.setFullName("S");
        u.setPasswordHash("hashed");
        u.setRole(Role.STUDENT);
        u.setEnabled(enabled);
        return u;
    }
}
