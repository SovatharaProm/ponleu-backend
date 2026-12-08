package com.ponleu.repository;

import com.ponleu.entity.AccessAuditEntry;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccessAuditRepository extends JpaRepository<AccessAuditEntry, Long> {
}
