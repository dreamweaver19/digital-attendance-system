package com.attendance.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Enables JPA Auditing so @CreatedDate and @LastModifiedDate are auto-populated.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}
