package com.examportal.user;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByRole(UserRole role);

    boolean existsByIdAndActiveTrue(Long id);

    Optional<User> findFirstByRoleOrderByIdAsc(UserRole role);

    List<User> findAllByOrderByIdAsc();
}
