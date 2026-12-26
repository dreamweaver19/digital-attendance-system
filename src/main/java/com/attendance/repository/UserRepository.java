package com.attendance.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import com.attendance.model.User;

public interface UserRepository extends JpaRepository<User,Long>{

Optional<User> findByEmail(String email);

boolean existsByRoleAndEnabledTrue(com.attendance.model.Role role);

boolean existsByEmail(String email);

}
