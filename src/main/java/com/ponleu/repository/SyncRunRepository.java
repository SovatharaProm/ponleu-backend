package com.ponleu.repository;

import com.ponleu.entity.SyncRun;
import com.ponleu.enums.SyncRunStatus;
import com.ponleu.enums.SyncTrigger;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface SyncRunRepository extends JpaRepository<SyncRun, Long>, JpaSpecificationExecutor<SyncRun> {

    boolean existsByStatusAndStartedAtAfter(SyncRunStatus status, OffsetDateTime startedAfter);

    Optional<SyncRun> findFirstByStatusAndStartedAtAfterOrderByIdDesc(SyncRunStatus status, OffsetDateTime startedAfter);

    Optional<SyncRun> findFirstByStatusNotOrderByIdDesc(SyncRunStatus status);

    Optional<SyncRun> findFirstByTriggerAndStatusNotOrderByIdDesc(SyncTrigger trigger, SyncRunStatus status);

    List<SyncRun> findByStatus(SyncRunStatus status);
}
