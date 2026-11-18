package com.sujog.security;

import com.sujog.domain.Role;

public record AuthUser(Long id, String email, Role role) {
}
