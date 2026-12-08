package com.ponleu.repository;

import com.ponleu.entity.ExchangeLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ExchangeLogRepository extends JpaRepository<ExchangeLog, Long>, JpaSpecificationExecutor<ExchangeLog> {
}
