package com.ponleu.repository;

import com.ponleu.entity.MlvtReturnee;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface MlvtReturneeRepository extends JpaRepository<MlvtReturnee, Long> {

    Optional<MlvtReturnee> findByRecordId(String recordId);

    List<MlvtReturnee> findByNationalIdHash(String nationalIdHash);

    @Query("select count(r) from MlvtReturnee r where not exists (select 1 from TaskReturnee tr where tr.id.returneeId = r.id)")
    long countWithoutTask();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from MlvtReturnee r where r.id = :id")
    Optional<MlvtReturnee> findForUpdate(Long id);

    @Query("select r.id from MlvtReturnee r where r.nationalIdHash in :hashes")
    List<Long> findIdsByNationalIdHashes(Collection<String> hashes);

    @Query("select r from MlvtReturnee r join TaskReturnee tr on tr.id.returneeId = r.id where tr.id.taskId = :taskId order by r.recordId")
    List<MlvtReturnee> findLinkedToTask(Long taskId);

    @Query("""
            select max(r.returnDate) from MlvtReturnee r join TaskReturnee tr on tr.id.returneeId = r.id
            where tr.id.taskId = :taskId and r.nationalIdHash = :nationalIdHash
            """)
    Optional<LocalDate> findLatestReturnOnTask(Long taskId, String nationalIdHash);
}
