package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.support.ApiClient;
import com.ponleu.support.IntegrationTest;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PullSyncTest extends IntegrationTest {

    private String page(List<Map<String, Object>> records, boolean hasMore, String nextCursor) {
        return jsonMapper.writeValueAsString(Map.of("data", records, "pagination", Map.of("hasMore", hasMore, "nextCursor", nextCursor)));
    }

    @Test
    void scheduledPullReadsEveryPageAdvancesTheCursorAndRecordsEachCamdxTransaction() {
        drainJobs();
        String run = unique("pull");
        OffsetDateTime now = OffsetDateTime.now(clock);
        CAMDX.enqueueMlvtPage(page(List.of(
                returnee(run + "-1", unique("PID"), "120801", "UNEMPLOYED", now),
                returnee(run + "-2", unique("PID"), "120802", "UNEMPLOYED", now)), true, run + "-cursor-1"));
        CAMDX.enqueueMlvtPage(page(List.of(
                returnee(run + "-3", unique("PID"), "999999", "UNEMPLOYED", now)), false, run + "-cursor-2"));

        ApiClient.Response triggered = api().post("/api/v1/admin/sources/MLVT/sync", rootToken(), Map.of());
        assertThat(triggered.status()).isEqualTo(202);
        assertThat(triggered.data().path("jobsQueued").asInt()).isEqualTo(1);
        assertThat(jobRunner.runDueJobs()).isEqualTo(1);

        List<String> channels = jdbc.sql("SELECT ingestion_channel FROM vulnerability_events WHERE source_reference LIKE :prefix")
                .param("prefix", run + "-%").query(String.class).list();
        assertThat(channels).hasSize(3).containsOnly("SCHEDULED_PULL");
        List<String> transactions = jdbc.sql("""
                SELECT t.transaction_id || ':' || t.accepted_count || '/' || t.quarantined_count
                FROM camdx_transactions t
                WHERE t.transaction_id IN (SELECT transaction_id FROM vulnerability_events WHERE source_reference LIKE :prefix)
                ORDER BY t.received_at
                """).param("prefix", run + "-%").query(String.class).list();
        assertThat(transactions).hasSize(2);
        assertThat(transactions.get(0)).startsWith("STUB-").endsWith(":2/0");
        assertThat(transactions.get(1)).endsWith(":0/1");

        String cursor = jdbc.sql("""
                SELECT c.last_cursor FROM sync_checkpoints c JOIN data_sources s USING (source_id)
                WHERE s.source_code = 'MLVT' AND c.consecutive_failures = 0 AND c.last_successful_sync IS NOT NULL
                """).query(String.class).single();
        assertThat(cursor).isEqualTo(run + "-cursor-2");
        assertThat(CAMDX.lastHeader("X-Road-Client")).isEqualTo("KH/TEST/PONLEU/tests");
        assertThat(CAMDX.lastHeader("X-Camdx-Api-Key")).isEqualTo("test-api-key");
    }

    @Test
    void aRecordWithoutAPersonIsQuarantinedAndTheCursorStillMovesPastIt() {
        drainJobs();
        String run = unique("pull");
        OffsetDateTime now = OffsetDateTime.now(clock);
        Map<String, Object> anonymous = new HashMap<>(returnee(run + "-anonymous", "unused", "120801", "UNEMPLOYED", now));
        anonymous.remove("personId");
        CAMDX.enqueueMlvtPage(page(List.of(anonymous, returnee(run + "-complete", unique("PID"), "120801", "UNEMPLOYED", now)),
                false, run + "-cursor"));

        api().post("/api/v1/admin/sources/MLVT/sync", rootToken(), Map.of());
        assertThat(jobRunner.runDueJobs()).isEqualTo(1);

        assertThat(eventStatus(run + "-anonymous")).isEqualTo("QUARANTINED");
        assertThat(eventStatus(run + "-complete")).isEqualTo("RECEIVED");
        assertThat(jdbc.sql("""
                SELECT c.last_cursor FROM sync_checkpoints c JOIN data_sources s USING (source_id) WHERE s.source_code = 'MLVT'
                """).query(String.class).single()).isEqualTo(run + "-cursor");
    }

    @Test
    void onlyPullCapableSourcesCanBeSynced() {
        assertThat(api().post("/api/v1/admin/sources/IDPOOR/sync", rootToken(), Map.of()).code()).isEqualTo("PULL_NOT_SUPPORTED");
    }
}
