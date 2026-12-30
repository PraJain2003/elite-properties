package com.eliteproperties.repository;

import com.eliteproperties.entity.Role;
import com.eliteproperties.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UserRepository extends JpaRepository<User, String>, JpaSpecificationExecutor<User> {
    Optional<User> findByEmailIgnoreCase(String email);
    Optional<User> findByEmailIgnoreCaseAndRole(String email, Role role);
    boolean existsByEmailIgnoreCase(String email);
    long countByRoleAndStatusNot(Role role, String status);
}
