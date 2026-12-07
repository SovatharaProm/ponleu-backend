package com.ponleu.audit;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AccessAuditRepository extends JpaRepository<AccessAuditEntry, Long> {
}
