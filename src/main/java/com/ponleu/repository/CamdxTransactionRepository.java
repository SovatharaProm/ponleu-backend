package com.ponleu.repository;

import com.ponleu.entity.CamdxTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CamdxTransactionRepository extends JpaRepository<CamdxTransaction, String> {

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO camdx_transactions (id, data_source_id)
            VALUES (:transactionId, :sourceId)
            ON CONFLICT (id) DO NOTHING
            """)
    int insertIfAbsent(String transactionId, Long sourceId);
}
