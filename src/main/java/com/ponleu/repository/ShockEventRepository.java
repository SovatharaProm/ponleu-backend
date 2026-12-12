package com.ponleu.repository;

import com.ponleu.entity.ShockEvent;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ShockEventRepository extends JpaRepository<ShockEvent, Long> {

    @Query("select e.camdxEventId from ShockEvent e where e.camdxEventId in :eventIds")
    List<String> findKnownEventIds(Collection<String> eventIds);

    Optional<ShockEvent> findFirstByReturneeIdOrderByIdDesc(Long returneeId);
}
