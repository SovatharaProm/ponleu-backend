package com.ponleu.repository;

import com.ponleu.entity.TaskVisit;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskVisitRepository extends JpaRepository<TaskVisit, Long> {

    Optional<TaskVisit> findByTaskId(Long taskId);
}
