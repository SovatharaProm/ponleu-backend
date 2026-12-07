package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.job.FailedRecordLog;
import com.ponleu.support.ApiClient;
import com.ponleu.support.IntegrationTest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class RetryAndFailureLogTest extends IntegrationTest {

    @Autowired
    private FailedRecordLog failedRecords;

    private record JobState(Long id, String status, int attempts, String lastError) {
    }

    private JobState verifyJob(Long eventId) {
        return jdbc.sql("SELECT job_id, status, attempts, last_error FROM processing_jobs WHERE event_id = :eventId AND job_type = 'VERIFY_EVENT' ORDER BY created_at DESC LIMIT 1")
                .param("eventId", eventId)
                .query((rs, row) -> new JobState(rs.getObject(1, Long.class), rs.getString(2), rs.getInt(3), rs.getString(4)))
                .single();
    }

    @Test
    void retriesThreeTimesThenWritesTheFailedRecordToTheDailyFile() throws IOException {
        drainJobs();
        CAMDX.failIdpoor(4);
        String transactionId = unique("CDX");
        String returneeId = unique("RET");
        push("MLVT", transactionId, List.of(returnee(returneeId, unique("PID"), "120801", "UNEMPLOYED", OffsetDateTime.now(clock))));
        Long eventId = eventId(returneeId);

        for (int attempt = 1; attempt <= 3; attempt++) {
            assertThat(jobRunner.runDueJobs()).isEqualTo(1);
            JobState state = verifyJob(eventId);
            assertThat(state.status()).isEqualTo("QUEUED");
            assertThat(state.attempts()).isEqualTo(attempt);
            assertThat(state.lastError()).contains("HTTP 503");
        }
        assertThat(jobRunner.runDueJobs()).isEqualTo(1);
        JobState failed = verifyJob(eventId);
        assertThat(failed.status()).isEqualTo("FAILED");
        assertThat(failed.attempts()).isEqualTo(4);
        assertThat(eventStatus(returneeId)).isEqualTo("FAILED");
        assertThat(jdbc.sql("SELECT count(*) FROM exchange_logs WHERE event_id = :eventId AND exchange_status = 'SERVER_ERROR'")
                .param("eventId", eventId).query(Long.class).single()).isEqualTo(4);

        Path file = failedRecords.fileFor(LocalDate.now(clock));
        assertThat(file.getFileName().toString()).isEqualTo("failed-records-" + LocalDate.now(clock) + ".jsonl");
        JsonNode line = Files.readAllLines(file).stream()
                .map(jsonMapper::readTree)
                .filter(node -> node.path("jobId").asString().equals(failed.id().toString()))
                .findFirst()
                .orElseThrow();
        assertThat(line.path("jobType").asString()).isEqualTo("VERIFY_EVENT");
        assertThat(line.path("attempts").asInt()).isEqualTo(4);
        assertThat(line.path("transactionId").asString()).isEqualTo(transactionId);
        assertThat(line.path("sourceReference").asString()).isEqualTo(returneeId);
        assertThat(line.path("sourceCode").asString()).isEqualTo("MLVT");

        String root = rootToken();
        assertThat(ids(api().get("/api/v1/admin/jobs?status=FAILED&limit=200", root).data())).contains(failed.id().toString());
        ApiClient.Response retried = api().post("/api/v1/admin/jobs/" + failed.id() + "/retry", root, Map.of());
        assertThat(retried.status()).isEqualTo(202);
        assertThat(eventStatus(returneeId)).isEqualTo("RECEIVED");

        drainJobs();
        assertThat(eventStatus(returneeId)).isEqualTo("REFERRED");
        assertThat(verifyJob(eventId).status()).isEqualTo("SUCCEEDED");
    }

    private static List<String> ids(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false).map(node -> node.path("id").asString()).toList();
    }
}
