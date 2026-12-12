package com.ponleu.repository;

import com.ponleu.model.TargetCount;
import com.ponleu.entity.Submission;
import com.ponleu.enums.SubmissionStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface SubmissionRepository extends JpaRepository<Submission, Long>, JpaSpecificationExecutor<Submission> {

    List<Submission> findByTaskIdOrderByTarget(Long taskId);

    long countByStatus(SubmissionStatus status);

    @Query("""
            select new com.ponleu.model.TargetCount(s.target, count(s)) from Submission s
            where s.status = com.ponleu.enums.SubmissionStatus.SENT and s.taskId in (select t.id from Task t where t.assignedOfficer.id = :officerId)
            group by s.target
            """)
    List<TargetCount> countSentByTargetForOfficer(Long officerId);
}
