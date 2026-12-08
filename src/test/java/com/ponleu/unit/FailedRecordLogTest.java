package com.ponleu.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.config.StorageProperties;
import com.ponleu.enums.JobTarget;
import com.ponleu.enums.JobType;
import com.ponleu.model.FailedRecord;
import com.ponleu.service.FailedRecordLog;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class FailedRecordLogTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    private static FailedRecord failure(OffsetDateTime at, String transactionId) {
        return new FailedRecord(at, 41L, JobType.MATCH_RETURNEE, JobTarget.RETURNEE, 42L, 4,
                List.of(30L, 60L, 90L), "IllegalStateException: Returnee 42 no longer exists", "MLVT", transactionId, "RET-1");
    }

    @Test
    void writesOneJsonLinePerFailureIntoAFileNamedAfterTheLocalDay(@TempDir Path storage) throws IOException {
        FailedRecordLog log = new FailedRecordLog(new StorageProperties(storage.toString()), jsonMapper);

        log.append(failure(OffsetDateTime.parse("2026-12-05T23:59:00+07:00"), "CDX-A"));
        log.append(failure(OffsetDateTime.parse("2026-12-05T23:59:30+07:00"), "CDX-B"));
        log.append(failure(OffsetDateTime.parse("2026-12-06T00:00:10+07:00"), "CDX-C"));

        Path first = storage.resolve("failed-records").resolve("failed-records-2026-12-05.jsonl");
        Path second = storage.resolve("failed-records").resolve("failed-records-2026-12-06.jsonl");
        assertThat(log.fileFor(LocalDate.of(2026, 12, 5))).isEqualTo(first);
        assertThat(Files.readAllLines(first)).hasSize(2);
        assertThat(Files.readAllLines(second)).hasSize(1);

        JsonNode line = jsonMapper.readTree(Files.readAllLines(second).getFirst());
        assertThat(line.path("transactionId").asString()).isEqualTo("CDX-C");
        assertThat(line.path("jobType").asString()).isEqualTo("MATCH_RETURNEE");
        assertThat(line.path("attempts").asInt()).isEqualTo(4);
        assertThat(line.path("retryDelaySeconds").toString()).isEqualTo("[30,60,90]");
    }
}
