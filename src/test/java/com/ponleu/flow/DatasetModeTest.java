package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.support.IntegrationTest;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

@TestPropertySource(properties = "ponleu.sources.mode=DATASET")
class DatasetModeTest extends IntegrationTest {

    private static final Map<String, String> EXPECTED = Map.ofEntries(
            Map.entry("RET001", "REFERRED SP002 REASSESSMENT HIGH 010201"),
            Map.entry("RET002", "REFERRED SP001 INITIAL_ASSESSMENT HIGH 010202"),
            Map.entry("RET003", "REFERRED SP001 INITIAL_ASSESSMENT HIGH 010202"),
            Map.entry("RET004", "NO_ACTION"),
            Map.entry("RET005", "REFERRED SP004 ASSISTANCE_REVIEW MEDIUM 020102"),
            Map.entry("RET006", "NO_ACTION"),
            Map.entry("RET007", "REFERRED SP002 REASSESSMENT HIGH 170102"),
            Map.entry("RET008", "NO_ACTION"),
            Map.entry("RET009", "REFERRED SP006 MANUAL_VERIFICATION MEDIUM 220103"),
            Map.entry("RET010", "QUARANTINED MISSING_PERSON_REFERENCE"),
            Map.entry("RET011", "REFERRED SP001 INITIAL_ASSESSMENT HIGH 240102"),
            Map.entry("RET012", "REFERRED SP007 DISCREPANCY_REVIEW MEDIUM 010201"),
            Map.entry("RET013", "NO_ACTION"),
            Map.entry("RET014", "REFERRED SP001 INITIAL_ASSESSMENT HIGH 020101"),
            Map.entry("RET015", "REFERRED SP002 REASSESSMENT HIGH 020102"),
            Map.entry("RET016", "QUARANTINED UNKNOWN_COMMUNE"));

    private record Outcome(String returneeId, String summary, String referralId) {
    }

    private List<Outcome> outcomes() {
        return jdbc.sql("""
                SELECT e.source_reference,
                       concat_ws(' ', e.processing_status, e.quarantine_reason, r.rule_id, r.referral_type, r.priority, r.commune_code),
                       r.referral_id::text
                FROM vulnerability_events e
                JOIN data_sources s ON s.source_id = e.source_id AND s.source_code = 'MLVT'
                LEFT JOIN referrals r ON r.referral_id = e.referral_id
                WHERE e.source_reference IN (:returnees)
                """)
                .param("returnees", EXPECTED.keySet())
                .query((row, number) -> new Outcome(row.getString(1), row.getString(2), row.getString(3)))
                .list();
    }

    private void syncFromTheStart() {
        jdbc.sql("UPDATE sync_checkpoints SET last_cursor = NULL WHERE source_id = (SELECT source_id FROM data_sources WHERE source_code = 'MLVT')")
                .update();
        assertThat(api().post("/api/v1/admin/sources/MLVT/sync", rootToken(), Map.of()).status()).isEqualTo(202);
        drainJobs();
    }

    @Test
    void theMlvtAndIdpoorDatasetTablesFlowThroughTheRulesIntoReferrals() {
        syncFromTheStart();

        List<Outcome> outcomes = outcomes();
        assertThat(outcomes.stream().collect(Collectors.toMap(Outcome::returneeId, Outcome::summary))).isEqualTo(EXPECTED);
        Map<String, String> referralByReturnee = outcomes.stream()
                .filter(outcome -> outcome.referralId() != null)
                .collect(Collectors.toMap(Outcome::returneeId, Outcome::referralId));
        assertThat(referralByReturnee.get("RET003")).isEqualTo(referralByReturnee.get("RET002"));
        assertThat(jdbc.sql("SELECT count(*) FROM exchange_logs WHERE correlation_id LIKE 'DATASET-%'").query(Long.class).single()).isZero();
    }

    @Test
    void theVillageOfficerSeesTheReturneeNameWhileAdminsSeeItMasked() {
        syncFromTheStart();
        String root = rootToken();
        String officerUsername = unique("officer");
        Long officerId = createOfficer(root, officerUsername, List.of());
        Long ouThum = jdbc.sql("SELECT village_id FROM villages WHERE village_code = '01020101' AND validation_status = 'VALID'")
                .query(Long.class)
                .single();
        api().post("/api/v1/admin/users/" + officerId + "/villages", root, Map.of("villageIds", List.of(ouThum)));
        Long referralId = jdbc.sql("SELECT referral_id FROM vulnerability_events WHERE source_reference = 'RET001'").query(Long.class).single();

        JsonNode officerView = api().get("/api/v1/referrals/" + referralId, api().login(officerUsername, "officer-password")).data();
        JsonNode adminView = api().get("/api/v1/referrals/" + referralId, root).data();

        assertThat(officerView.path("village").path("nameEn").asString()).isEqualTo("Ou Thum");
        assertThat(officerView.path("householdReference").asString()).isEqualTo("HH001");
        assertThat(officerView.path("events").get(0).path("personReference").asString()).isEqualTo("PID001");
        assertThat(officerView.path("events").get(0).path("personNameEn").asString()).isEqualTo("Sok Dara");
        assertThat(officerView.path("events").get(0).path("personNameKh").asString()).isEqualTo("សុខ ដារ៉ា");
        assertThat(adminView.path("personDataMasked").asBoolean()).isTrue();
        assertThat(adminView.path("householdReference").asString()).isEqualTo("**001");
        assertThat(adminView.path("events").get(0).path("personReference").asString()).isEqualTo("***001");
        assertThat(adminView.path("events").get(0).path("personNameEn").asString()).isEqualTo("S** D***");
        assertThat(adminView.path("events").get(0).path("personNameKh").asString()).startsWith("ស").doesNotContain("ុខ");
    }

    @Test
    void aRowAddedToTheDatasetTablesIsPickedUpByTheNextSync() {
        String returneeId = unique("RET");
        String personId = unique("PID");
        jdbc.sql("""
                INSERT INTO dataset.mlvt_returnees (returnee_id, person_id, full_name_en, full_name_kh, return_date, return_from,
                    employment_status, commune_code, created_at, updated_at)
                VALUES (:returnee, :person, 'Test Returnee', 'Test Returnee', current_date, 'TH', 'UNEMPLOYED', '240101', now(), now())
                """).param("returnee", returneeId).param("person", personId).update();
        jdbc.sql("""
                INSERT INTO dataset.idpoor_household_statuses (person_id, identity_match_status, household_id, registration_status,
                    assessment_status, commune_code, updated_at)
                VALUES (:person, 'MATCHED', :household, 'NOT_REGISTERED', 'NOT_ASSESSED', '240101', now())
                """).param("person", personId).param("household", unique("HH")).update();

        syncFromTheStart();

        assertThat(jdbc.sql("""
                SELECT concat_ws(' ', e.processing_status, r.rule_id, r.referral_type, r.commune_code)
                FROM vulnerability_events e JOIN referrals r ON r.referral_id = e.referral_id
                WHERE e.source_reference = :returnee
                """).param("returnee", returneeId).query(String.class).single())
                .isEqualTo("REFERRED SP001 INITIAL_ASSESSMENT 240101");
    }
}
