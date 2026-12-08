package com.ponleu.repository;

import com.ponleu.entity.SourceSystem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SourceSystemRepository extends JpaRepository<SourceSystem, Long> {

    Optional<SourceSystem> findByCode(String code);

    List<SourceSystem> findAllByOrderByCode();
}
