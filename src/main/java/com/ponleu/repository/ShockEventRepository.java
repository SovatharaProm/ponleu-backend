package com.ponleu.repository;

import com.ponleu.entity.ShockEvent;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShockEventRepository extends JpaRepository<ShockEvent, Long> {

    Optional<ShockEvent> findByCamdxEventId(String camdxEventId);

    Optional<ShockEvent> findFirstByReturneeIdOrderByIdDesc(Long returneeId);
}
