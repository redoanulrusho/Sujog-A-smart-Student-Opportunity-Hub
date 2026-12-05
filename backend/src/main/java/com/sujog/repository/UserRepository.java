package com.sujog.repository;

import com.sujog.domain.Role;
import com.sujog.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    List<User> findByRoleInAndEnabledTrue(Collection<Role> roles);

    boolean existsByEmailIgnoreCase(String email);
}
