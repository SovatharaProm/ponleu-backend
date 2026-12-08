package com.ponleu.repository;

import com.ponleu.entity.Submission;
import com.ponleu.enums.SubmissionStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    List<Submission> findByTaskIdOrderByTarget(Long taskId);

    long countByStatus(SubmissionStatus status);

    List<Submission> findByStatusOrderByIdDesc(SubmissionStatus status);
}
