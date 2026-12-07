package com.ponleu.ingestion;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CamdxTransactionRepository extends JpaRepository<CamdxTransaction, String> {

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO camdx_transactions (transaction_id, source_id, ingestion_channel, service_name)
            VALUES (:transactionId, :sourceId, :channel, :serviceName)
            ON CONFLICT (transaction_id) DO NOTHING
            """)
    int insertIfAbsent(String transactionId, Long sourceId, String channel, String serviceName);
}
