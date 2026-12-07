package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.support.ApiClient;
import com.ponleu.support.IntegrationTest;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class ReferralPipelineTest extends IntegrationTest {

    private static final String TUEK_THLA = "120802";

    private record Outcome(String eventStatus, String referralType, String ruleId, Long referralId, Long officerId) {
    }

    private Outcome outcome(String returneeId) {
        return jdbc.sql("""
                SELECT e.processing_status, r.referral_type, r.rule_id, r.referral_id, r.assigned_officer_id
                FROM vulnerability_events e
                LEFT JOIN referrals r ON r.referral_id = e.referral_id
                WHERE e.source_reference = :reference
                """)
                .param("reference", returneeId)
                .query((rs, row) -> new Outcome(rs.getString(1), rs.getString(2), rs.getString(3),
                        rs.getObject(4, Long.class), rs.getObject(5, Long.class)))
                .single();
    }

    @Test
    void pushedReturneesAreVerifiedEvaluatedAndRoutedToTheVillageOfficer() {
        drainJobs();
        String root = rootToken();
        String officerUsername = unique("officer");
        Long officerId = createOfficer(root, officerUsername, List.of(TUEK_THLA));
        String run = unique("p");
        OffsetDateTime now = OffsetDateTime.now(clock);

        String notRegistered = run + "-not-registered";
        String outdated = run + "-outdated";
        String pending = run + "-pending";
        String conflict = run + "-conflict";
        String notFound = run + "-not-found";
        String employed = run + "-employed";
        CAMDX.household(notRegistered, matchedHousehold(notRegistered, "HH-" + notRegistered, "NOT_REGISTERED", "NONE", "NOT_ASSESSED", null, null, TUEK_THLA));
        CAMDX.household(outdated, matchedHousehold(outdated, "HH-" + run, "REGISTERED", "EXPIRED", "COMPLETED", "ASM-OLD", "2024-06-15", TUEK_THLA));
        CAMDX.household(pending, matchedHousehold(pending, "HH-" + pending, "REGISTERED", "EXPIRED", "PENDING", "ASM-P", "2023-01-01", TUEK_THLA));
        CAMDX.household(conflict, matchedHousehold(conflict, "HH-" + conflict, "REGISTERED", "EXPIRED", "COMPLETED", "ASM-C", "2024-01-01", "010201"));
        CAMDX.household(employed, matchedHousehold(employed, "HH-" + employed, "REGISTERED", "ACTIVE", "COMPLETED", "ASM-E",
                now.toLocalDate().minusMonths(2).toString(), TUEK_THLA));

        String transactionId = unique("CDX");
        List<Map<String, Object>> records = List.of(
                inVillage(returnee("RET-" + notRegistered, notRegistered, TUEK_THLA, "UNEMPLOYED", now), firstValidVillageCode(TUEK_THLA)),
                returnee("RET-" + outdated, outdated, TUEK_THLA, "UNEMPLOYED", now),
                returnee("RET-" + pending, pending, TUEK_THLA, "UNEMPLOYED", now),
                returnee("RET-" + conflict, conflict, TUEK_THLA, "UNEMPLOYED", now),
                returnee("RET-" + notFound, notFound, TUEK_THLA, "UNEMPLOYED", now),
                returnee("RET-" + employed, employed, TUEK_THLA, "EMPLOYED", now));
        assertThat(push("MLVT", transactionId, records).data().path("accepted").asInt()).isEqualTo(6);

        drainJobs();

        Outcome initial = outcome("RET-" + notRegistered);
        assertThat(initial.eventStatus()).isEqualTo("REFERRED");
        assertThat(initial.referralType()).isEqualTo("INITIAL_ASSESSMENT");
        assertThat(initial.ruleId()).isEqualTo("SP001");
        assertThat(initial.officerId()).isEqualTo(officerId);
        assertThat(outcome("RET-" + outdated).ruleId()).isEqualTo("SP002");
        assertThat(outcome("RET-" + pending).eventStatus()).isEqualTo("NO_ACTION");
        assertThat(outcome("RET-" + conflict).referralType()).isEqualTo("DISCREPANCY_REVIEW");
        assertThat(outcome("RET-" + notFound).referralType()).isEqualTo("MANUAL_VERIFICATION");
        assertThat(outcome("RET-" + employed).eventStatus()).isEqualTo("NO_ACTION");

        String officerToken = api().login(officerUsername, "officer-password");
        ApiClient.Response inbox = api().get("/api/v1/referrals?communeCode=" + TUEK_THLA + "&size=100", officerToken);
        List<String> ids = StreamSupport.stream(inbox.data().path("items").spliterator(), false).map(item -> item.path("id").asString()).toList();
        assertThat(ids).contains(initial.referralId().toString(), outcome("RET-" + outdated).referralId().toString());

        ApiClient.Response detail = api().get("/api/v1/referrals/" + initial.referralId(), officerToken);
        JsonNode event = detail.data().path("events").get(0);
        assertThat(event.path("transactionId").asString()).isEqualTo(transactionId);
        assertThat(event.path("personReference").asString()).isEqualTo(notRegistered);
        assertThat(detail.data().path("village").path("code").asString()).isEqualTo(firstValidVillageCode(TUEK_THLA));
        assertThat(detail.data().path("personDataMasked").asBoolean()).isFalse();
        JsonNode adminView = api().get("/api/v1/referrals/" + initial.referralId(), root).data();
        assertThat(adminView.path("personDataMasked").asBoolean()).isTrue();
        assertThat(adminView.path("events").get(0).path("personReference").asString())
                .startsWith("*").endsWith(notRegistered.substring(notRegistered.length() - 3));
        List<String> actions = StreamSupport.stream(detail.data().path("history").spliterator(), false).map(entry -> entry.path("action").asString()).toList();
        assertThat(actions).containsExactly("CREATED", "ASSIGNED");

        String sibling = run + "-sibling";
        CAMDX.household(sibling, matchedHousehold(sibling, "HH-" + run, "REGISTERED", "EXPIRED", "COMPLETED", "ASM-OLD", "2024-06-15", TUEK_THLA));
        push("MLVT", unique("CDX"), List.of(returnee("RET-" + sibling, sibling, TUEK_THLA, "UNEMPLOYED", now)));
        drainJobs();
        assertThat(outcome("RET-" + sibling).referralId()).isEqualTo(outcome("RET-" + outdated).referralId());
    }
}
