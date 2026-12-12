package com.ponleu.repository;

import com.ponleu.entity.SourceArea;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SourceAreaRepository extends JpaRepository<SourceArea, Long> {

    Optional<SourceArea> findByCamdxAreaId(String camdxAreaId);
}
