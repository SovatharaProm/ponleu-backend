package com.ponleu.repository;

import com.ponleu.entity.TaskActivity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskActivityRepository extends JpaRepository<TaskActivity, Long> {

    List<TaskActivity> findByTaskIdOrderByCreatedAtAscIdAsc(Long taskId);
}
