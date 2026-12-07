package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.support.ApiClient;
import com.ponleu.support.IntegrationTest;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CamdxPushTest extends IntegrationTest {

    private String quarantineReason(String returneeId) {
        return jdbc.sql("SELECT quarantine_reason FROM vulnerability_events WHERE source_reference = :reference")
                .param("reference", returneeId)
                .query(String.class)
                .single();
    }

    private long count(String sql, String parameter) {
        return jdbc.sql(sql).param("value", parameter).query(Long.class).single();
    }

    @Test
    void acceptsASignedPushAndQuarantinesUnknownCommunes() {
        String transactionId = unique("CDX");
        String valid = unique("RET");
        String unknownCommune = unique("RET");
        OffsetDateTime now = OffsetDateTime.now(clock);

        ApiClient.Response response = push("MLVT", transactionId, List.of(
                returnee(valid, unique("PID"), "120801", "UNEMPLOYED", now),
                returnee(unknownCommune, unique("PID"), "999999", "UNEMPLOYED", now)));

        assertThat(response.status()).isEqualTo(202);
        assertThat(response.code()).isEqualTo("PUSH_ACCEPTED");
        assertThat(response.data().path("accepted").asInt()).isEqualTo(1);
        assertThat(response.data().path("quarantined").asInt()).isEqualTo(1);
        assertThat(eventStatus(valid)).isEqualTo("RECEIVED");
        assertThat(eventStatus(unknownCommune)).isEqualTo("QUARANTINED");
        assertThat(count("SELECT count(*) FROM vulnerability_events WHERE transaction_id = :value", transactionId)).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM processing_jobs WHERE event_id = (SELECT event_id FROM vulnerability_events WHERE source_reference = :value)", valid))
                .isEqualTo(1);
        assertThat(count("SELECT accepted_count FROM camdx_transactions WHERE transaction_id = :value", transactionId)).isEqualTo(1);
    }

    @Test
    void quarantinesRecordsMissingAPersonOrCommuneWithoutRejectingTheRestOfThePush() {
        String transactionId = unique("CDX");
        String complete = unique("RET");
        String withoutPerson = unique("RET");
        String withoutCommune = unique("RET");
        OffsetDateTime now = OffsetDateTime.now(clock);
        Map<String, Object> anonymous = new HashMap<>(returnee(withoutPerson, "unused", "120801", "UNEMPLOYED", now));
        anonymous.remove("personId");
        Map<String, Object> unlocated = new HashMap<>(returnee(withoutCommune, unique("PID"), "120801", "UNEMPLOYED", now));
        unlocated.put("communeCode", "");

        ApiClient.Response response = push("MLVT", transactionId, List.of(
                returnee(complete, unique("PID"), "120801", "UNEMPLOYED", now), anonymous, unlocated));

        assertThat(response.status()).isEqualTo(202);
        assertThat(response.data().path("accepted").asInt()).isEqualTo(1);
        assertThat(response.data().path("quarantined").asInt()).isEqualTo(2);
        assertThat(eventStatus(complete)).isEqualTo("RECEIVED");
        assertThat(quarantineReason(withoutPerson)).isEqualTo("MISSING_PERSON_REFERENCE");
        assertThat(quarantineReason(withoutCommune)).isEqualTo("UNKNOWN_COMMUNE");
    }

    @Test
    void replayingATransactionIdReturnsTheOriginalResultWithoutReprocessing() {
        String transactionId = unique("CDX");
        String returneeId = unique("RET");
        List<Map<String, Object>> records = List.of(returnee(returneeId, unique("PID"), "120801", "UNEMPLOYED", OffsetDateTime.now(clock)));

        assertThat(push("MLVT", transactionId, records).status()).isEqualTo(202);
        ApiClient.Response replay = push("MLVT", transactionId, records);

        assertThat(replay.status()).isEqualTo(200);
        assertThat(replay.code()).isEqualTo("PUSH_REPLAYED");
        assertThat(replay.data().path("replayed").asBoolean()).isTrue();
        assertThat(replay.data().path("accepted").asInt()).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM vulnerability_events WHERE source_reference = :value", returneeId)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM camdx_transactions WHERE transaction_id = :value", transactionId)).isEqualTo(1);
    }

    @Test
    void aSameVersionRecordInANewTransactionIsADuplicateButANewerVersionIsReprocessed() {
        String returneeId = unique("RET");
        String personId = unique("PID");
        OffsetDateTime first = OffsetDateTime.now(clock).minusHours(1);

        push("MLVT", unique("CDX"), List.of(returnee(returneeId, personId, "120801", "UNEMPLOYED", first)));
        ApiClient.Response duplicate = push("MLVT", unique("CDX"), List.of(returnee(returneeId, personId, "120801", "UNEMPLOYED", first)));
        assertThat(duplicate.data().path("duplicates").asInt()).isEqualTo(1);

        String newerTransaction = unique("CDX");
        ApiClient.Response newer = push("MLVT", newerTransaction, List.of(returnee(returneeId, personId, "120802", "EMPLOYED", first.plusMinutes(30))));
        assertThat(newer.data().path("accepted").asInt()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT transaction_id || '/' || commune_code FROM vulnerability_events WHERE source_reference = :value")
                .param("value", returneeId).query(String.class).single())
                .isEqualTo(newerTransaction + "/120802");
    }

    @Test
    void rejectsBadSignaturesStaleTimestampsAndInvalidPayloads() {
        Map<String, Object> payload = Map.of("transactionId", unique("CDX"), "service", "mlvt.returnees",
                "sentAt", OffsetDateTime.now(clock).toString(),
                "records", List.of(returnee(unique("RET"), unique("PID"), "120801", "UNEMPLOYED", OffsetDateTime.now(clock))));
        long now = clock.instant().getEpochSecond();

        assertThat(pushRaw("MLVT", payload, now, false).code()).isEqualTo("INVALID_SIGNATURE");
        assertThat(pushRaw("MLVT", payload, now - 3600, true).code()).isEqualTo("INVALID_SIGNATURE");

        ApiClient.Response invalid = pushRaw("MLVT", Map.of("service", "mlvt.returnees", "sentAt", OffsetDateTime.now(clock).toString(),
                "records", List.of()), now, true);
        assertThat(invalid.status()).isEqualTo(400);
        assertThat(invalid.code()).isEqualTo("VALIDATION_FAILED");
        assertThat(invalid.body().path("errors").toString()).contains("transactionId", "records");
    }

    @Test
    void onlySourcesConfiguredForPushAcceptIt() {
        assertThat(push("IDPOOR", unique("CDX"), List.of()).code()).isEqualTo("PUSH_NOT_SUPPORTED");
        assertThat(push("NOPE", unique("CDX"), List.of()).code()).isEqualTo("SOURCE_NOT_FOUND");
    }
}
