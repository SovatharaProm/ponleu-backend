package com.ponleu.repository;

import com.ponleu.entity.ExchangeLog;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExchangeLogRepository extends JpaRepository<ExchangeLog, Long> {

    List<ExchangeLog> findAllByOrderByIdDesc(Limit limit);
}
