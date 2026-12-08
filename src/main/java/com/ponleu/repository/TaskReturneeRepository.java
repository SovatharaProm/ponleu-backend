package com.ponleu.repository;

import com.ponleu.entity.TaskReturnee;
import com.ponleu.entity.TaskReturneeId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskReturneeRepository extends JpaRepository<TaskReturnee, TaskReturneeId> {
}
