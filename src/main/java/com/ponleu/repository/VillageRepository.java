package com.ponleu.repository;

import com.ponleu.entity.Village;
import com.ponleu.enums.VillageValidationStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VillageRepository extends JpaRepository<Village, Long> {

    Optional<Village> findByCodeAndStatus(String code, VillageValidationStatus status);
}
