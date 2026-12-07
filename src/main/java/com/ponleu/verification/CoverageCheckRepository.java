package com.ponleu.verification;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CoverageCheckRepository extends JpaRepository<CoverageCheck, Long> {

    Optional<CoverageCheck> findFirstByEventIdOrderByCheckedAtDesc(Long eventId);
}
