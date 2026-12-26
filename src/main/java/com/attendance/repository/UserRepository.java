package com.attendance.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import com.attendance.model.User;

public interface UserRepository extends JpaRepository<User,Long>{

@org.springframework.data.jpa.repository.Query("select u from User u join u.courses c where c.id = :id order by u.email")
java.util.List<User> assignedTo(Long id);

@org.springframework.data.jpa.repository.Query("select c.id from User u join u.courses c where u.email = :email")
java.util.List<Long> assignedIds(String email);

Optional<User> findByEmail(String email);

boolean existsByRoleAndEnabledTrue(com.attendance.model.Role role);

boolean existsByEmail(String email);

}
