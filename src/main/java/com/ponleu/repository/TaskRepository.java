package com.ponleu.repository;

import com.ponleu.entity.Task;
import com.ponleu.enums.TaskOutcome;
import com.ponleu.enums.UnassignedReason;
import com.ponleu.model.ReasonCount;
import com.ponleu.model.StatusCount;
import com.ponleu.model.OutcomeCount;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    @Override
    @EntityGraph(attributePaths = {"representative", "assignedOfficer", "commune.district.province"})
    Page<Task> findAll(Specification<Task> specification, Pageable pageable);

    Optional<Task> findByTaskNumber(String taskNumber);

    @Query("select new com.ponleu.model.StatusCount(t.status, count(t)) from Task t group by t.status")
    List<StatusCount> countByStatus();

    @Query("""
            select new com.ponleu.model.ReasonCount(t.unassignedReason, count(t)) from Task t
            where t.status <> com.ponleu.enums.TaskStatus.COMPLETED and t.assignedOfficer is null and t.unassignedReason is not null
            group by t.unassignedReason
            """)
    List<ReasonCount> countWaitingByReason();

    long countByOutcome(TaskOutcome outcome);

    @Query(nativeQuery = true, value = """
            SELECT avg(t.finished_at::date - r.return_date) FROM tasks t
            JOIN mlvt_returnees r ON r.id = t.representative_returnee_id
            WHERE t.outcome = 'VISITED'
            """)
    Double averageDaysFromReturnToVisit();

    @Query("""
            select t from Task t join TaskReturnee tr on tr.id.taskId = t.id
            where tr.id.returneeId = :returneeId and t.status <> com.ponleu.enums.TaskStatus.COMPLETED
            """)
    Optional<Task> findOpenLinkedTo(Long returneeId);

    @Query("""
            select t from Task t join TaskReturnee tr on tr.id.taskId = t.id
            where tr.id.returneeId = :returneeId
            order by t.createdAt desc, t.id desc
            limit 1
            """)
    Optional<Task> findLatestLinkedTo(Long returneeId);

    @Query("""
            select t from Task t
            where exists (select 1 from TaskReturnee tr join MlvtReturnee r on r.id = tr.id.returneeId
                          where tr.id.taskId = t.id and r.nationalIdHash = :nationalIdHash and r.id <> :returneeId)
            order by case when t.status = com.ponleu.enums.TaskStatus.COMPLETED then 1 else 0 end, t.createdAt desc, t.id desc
            limit 1
            """)
    Optional<Task> findLatestForPerson(String nationalIdHash, Long returneeId);

    @Query("select t from Task t where t.household.id = :householdId and t.status <> com.ponleu.enums.TaskStatus.COMPLETED")
    Optional<Task> findOpenForHousehold(Long householdId);

    @Query("""
            select t from Task t
            where t.status <> com.ponleu.enums.TaskStatus.COMPLETED and t.assignedOfficer is null
            and t.unassignedReason = :reason and t.commune.code in :communeCodes
            order by t.priorityRank desc, t.createdAt, t.id
            """)
    List<Task> findWaiting(UnassignedReason reason, Collection<String> communeCodes);

    @Query("""
            select t from Task t
            where t.status <> com.ponleu.enums.TaskStatus.COMPLETED and t.assignedOfficer.id = :officerId
            and (:communeCode is null or t.commune.code = :communeCode)
            order by t.priorityRank desc, t.createdAt, t.id
            """)
    List<Task> findOpenAssignedTo(Long officerId, String communeCode);

    @Query("""
            select count(t) > 0 from Task t
            where t.status <> com.ponleu.enums.TaskStatus.COMPLETED and t.assignedOfficer.id = :officerId
            """)
    boolean hasOpenAssignedTo(Long officerId);

    @Query(nativeQuery = true, value = """
            SELECT oc.officer_id FROM officer_communes oc
            JOIN users u ON u.id = oc.officer_id AND u.is_active AND u.role = 'OFFICER'
            WHERE oc.commune_code = :communeCode AND oc.revoked_at IS NULL AND oc.officer_id <> :excludedOfficerId
            ORDER BY (SELECT count(*) FROM tasks t WHERE t.assigned_officer_id = oc.officer_id AND t.status <> 'COMPLETED'), oc.officer_id
            LIMIT 1
            """)
    Optional<Long> findLeastLoadedOfficer(String communeCode, long excludedOfficerId);

    @Query(nativeQuery = true, value = """
            SELECT t.commune_code, count(*) FROM tasks t
            WHERE t.status <> 'COMPLETED' AND t.commune_code IN (:communeCodes)
            GROUP BY t.commune_code
            """)
    List<Object[]> countOpenByCommune(Collection<String> communeCodes);

    @Query(nativeQuery = true, value = """
            SELECT t.assigned_officer_id, count(*) FROM tasks t
            WHERE t.status <> 'COMPLETED' AND t.assigned_officer_id IN (:officerIds)
            GROUP BY t.assigned_officer_id
            """)
    List<Object[]> countOpenByOfficer(Collection<Long> officerIds);

    @Query("select new com.ponleu.model.StatusCount(t.status, count(t)) from Task t where t.assignedOfficer.id = :officerId group by t.status")
    List<StatusCount> countByStatusForOfficer(Long officerId);

    @Query("select count(t) from Task t where t.assignedOfficer.id = :officerId and t.status = com.ponleu.enums.TaskStatus.COMPLETED and t.finishedAt >= :since")
    long countCompletedSince(Long officerId, OffsetDateTime since);

    @Query("""
            select new com.ponleu.model.OutcomeCount(t.outcome, count(t)) from Task t
            where t.assignedOfficer.id = :officerId and t.outcome is not null group by t.outcome
            """)
    List<OutcomeCount> countOutcomesForOfficer(Long officerId);

    @Query(nativeQuery = true, value = """
            SELECT avg(EXTRACT(EPOCH FROM (finished_at - created_at)) / 86400) FROM tasks
            WHERE assigned_officer_id = :officerId AND status = 'COMPLETED' AND finished_at IS NOT NULL
            """)
    Double averageDaysToCompleteForOfficer(Long officerId);

    @Query("select min(t.createdAt) from Task t where t.assignedOfficer.id = :officerId and t.status <> com.ponleu.enums.TaskStatus.COMPLETED")
    OffsetDateTime oldestOpenCreatedAt(Long officerId);
}
