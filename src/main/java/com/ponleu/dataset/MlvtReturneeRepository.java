package com.ponleu.dataset;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MlvtReturneeRepository extends JpaRepository<MlvtReturnee, String> {

    @Query("select r from MlvtReturnee r where r.returnDate >= :fromDate order by r.updatedAt, r.returneeId")
    List<MlvtReturnee> findReturnedSince(LocalDate fromDate, Limit limit);

    @Query("""
            select r from MlvtReturnee r
            where r.updatedAt > :updatedAt or (r.updatedAt = :updatedAt and r.returneeId > :returneeId)
            order by r.updatedAt, r.returneeId
            """)
    List<MlvtReturnee> findAfter(OffsetDateTime updatedAt, String returneeId, Limit limit);
}
