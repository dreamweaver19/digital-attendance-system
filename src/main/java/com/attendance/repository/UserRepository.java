package com.attendance.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import com.attendance.model.User;

public interface UserRepository extends JpaRepository<User,Long>{

@org.springframework.data.jpa.repository.Query("select u from User u join u.courses c where c.id = :id order by u.email")
java.util.List<User> assignedTo(Long id);

@org.springframework.data.jpa.repository.Query("select c.id from User u join u.courses c where u.email = :email")
java.util.List<Long> assignedIds(String email);

@org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
@org.springframework.data.jpa.repository.Query("select u from User u where u.enabled=true and u.role=com.attendance.model.Role.ADMIN order by u.id")
java.util.List<User> lockAdmins();

Optional<User> findByEmail(String email);

boolean existsByRoleAndEnabledTrue(com.attendance.model.Role role);

@org.springframework.data.jpa.repository.Modifying
@org.springframework.data.jpa.repository.Query(value="delete from account_codes where user_id=:id", nativeQuery=true)
void clearCodes(Long id);

boolean existsByEmail(String email);

}
