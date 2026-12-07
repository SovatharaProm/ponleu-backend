package com.ponleu.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ponleu.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class WorkflowConstraintsTest extends IntegrationTest {

    private static final String COMMUNE = "010201";
    private static final String OTHER_COMMUNE = "010202";

    private Long user(String role) {
        return jdbc.sql("""
                INSERT INTO users (username, password_hash, full_name, role)
                VALUES (:username, 'hash', 'Test User', :role)
                RETURNING user_id
                """)
                .param("username", unique("user"))
                .param("role", role)
                .query(Long.class)
                .single();
    }

    private Long village(String communeCode) {
        return jdbc.sql("SELECT village_id FROM villages WHERE commune_code = :commune AND validation_status = 'VALID' ORDER BY village_code LIMIT 1")
                .param("commune", communeCode)
                .query(Long.class)
                .single();
    }

    private void assign(Long officerId, String communeCode) {
        jdbc.sql("INSERT INTO officer_villages (officer_id, village_id, commune_code, assigned_by) VALUES (:officer, :village, :commune, :officer)")
                .param("officer", officerId)
                .param("village", village(communeCode))
                .param("commune", communeCode)
                .update();
    }

    private Long referral(String household, Long officerId) {
        return referral(household, officerId, village(COMMUNE));
    }

    private Long referral(String household, Long officerId, Long villageId) {
        return jdbc.sql("""
                INSERT INTO referrals (household_reference, commune_code, village_id, assigned_officer_id, referral_type, priority,
                                       reason, recommended_action, rule_id, rule_version)
                VALUES (:household, :commune, :village, :officer, 'REASSESSMENT', 'HIGH',
                        'Recent return and older assessment', 'Review reassessment', 'SP002', 1)
                RETURNING referral_id
                """)
                .param("household", household)
                .param("commune", COMMUNE)
                .param("village", villageId)
                .param("officer", officerId)
                .query(Long.class)
                .single();
    }

    private Long mlvtEvent(String sourceReference) {
        String transactionId = unique("TX");
        jdbc.sql("""
                INSERT INTO camdx_transactions (transaction_id, source_id, ingestion_channel, service_name)
                SELECT :transactionId, source_id, 'SCHEDULED_PULL', 'mlvt.returnees' FROM data_sources WHERE source_code = 'MLVT'
                """)
                .param("transactionId", transactionId)
                .update();
        return jdbc.sql("""
                INSERT INTO vulnerability_events (source_id, source_reference, transaction_id, ingestion_channel, event_type,
                                                  person_reference, employment_status, commune_code, event_date)
                SELECT source_id, :reference, :transactionId, 'SCHEDULED_PULL', 'MIGRANT_RETURN', 'PID001', 'UNEMPLOYED', :commune, DATE '2026-11-25'
                FROM data_sources WHERE source_code = 'MLVT'
                RETURNING event_id
                """)
                .param("reference", sourceReference)
                .param("transactionId", transactionId)
                .param("commune", COMMUNE)
                .query(Long.class)
                .single();
    }

    @Test
    void generatesSequentialReferralNumbers() {
        Long id = referral(unique("HH"), null);
        String number = jdbc.sql("SELECT referral_number FROM referrals WHERE referral_id = :id").param("id", id).query(String.class).single();
        assertThat(number).matches("REF-\\d{8}");
    }

    @Test
    void rejectsSecondActiveReferralForTheSameHouseholdAndType() {
        String household = unique("HH");
        referral(household, null);
        assertThatThrownBy(() -> referral(household, null)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void allowsNewReferralOnceThePreviousOneIsClosed() {
        String household = unique("HH");
        Long first = referral(household, null);
        jdbc.sql("UPDATE referrals SET status = 'RESOLVED', resolution_reason = 'ASSESSMENT_COMPLETED', resolved_at = now() WHERE referral_id = :id")
                .param("id", first)
                .update();
        assertThat(referral(household, null)).isNotEqualTo(first);
    }

    @Test
    void rejectsClosingAReferralWithoutAReason() {
        Long id = referral(unique("HH"), null);
        assertThatThrownBy(() -> jdbc.sql("UPDATE referrals SET status = 'REJECTED', resolved_at = now() WHERE referral_id = :id")
                .param("id", id)
                .update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void acceptsAnOfficerAssignedToTheReferralVillage() {
        Long officer = user("OFFICER");
        assign(officer, COMMUNE);
        assertThat(referral(unique("HH"), officer)).isNotNull();
    }

    @Test
    void rejectsAnOfficerWhoIsNotAssignedToTheReferralVillage() {
        Long outsider = user("OFFICER");
        assign(outsider, OTHER_COMMUNE);
        assertThatThrownBy(() -> referral(unique("HH"), outsider)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsAnAssignedOfficerOnAReferralWithoutAVillage() {
        Long officer = user("OFFICER");
        assign(officer, COMMUNE);
        assertThatThrownBy(() -> referral(unique("HH"), officer, null)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsAReferralVillageOutsideItsCommune() {
        assertThatThrownBy(() -> referral(unique("HH"), null, village(OTHER_COMMUNE))).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void revokingAVillageUnassignsTheOfficerFromItsReferrals() {
        Long officer = user("OFFICER");
        assign(officer, COMMUNE);
        Long referralId = referral(unique("HH"), officer);
        jdbc.sql("DELETE FROM officer_villages WHERE officer_id = :officer")
                .param("officer", officer)
                .update();
        Long assigned = jdbc.sql("SELECT assigned_officer_id FROM referrals WHERE referral_id = :id")
                .param("id", referralId)
                .query(Long.class)
                .optional()
                .orElse(null);
        assertThat(assigned).isNull();
    }

    @Test
    void onlyOfficersCanBeAssignedVillages() {
        Long admin = user("ADMIN");
        assertThatThrownBy(() -> assign(admin, COMMUNE)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void keepsReferralHistoryAppendOnly() {
        Long id = referral(unique("HH"), null);
        jdbc.sql("INSERT INTO referral_history (referral_id, action, new_status) VALUES (:id, 'CREATED', 'PENDING_REVIEW')")
                .param("id", id)
                .update();
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM referral_history WHERE referral_id = :id").param("id", id).update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deduplicatesEventsBySourceReference() {
        String reference = unique("RET");
        mlvtEvent(reference);
        assertThatThrownBy(() -> mlvtEvent(reference)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void requiresJobsToTargetTheEntityTheirTypeExpects() {
        Long referralId = referral(unique("HH"), null);
        assertThatThrownBy(() -> jdbc.sql("INSERT INTO processing_jobs (job_type, referral_id) VALUES ('VERIFY_EVENT', :id)")
                .param("id", referralId)
                .update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void allowsOnlyOneActiveJobPerTarget() {
        Long eventId = mlvtEvent(unique("RET"));
        jdbc.sql("INSERT INTO processing_jobs (job_type, event_id) VALUES ('VERIFY_EVENT', :id)").param("id", eventId).update();
        assertThatThrownBy(() -> jdbc.sql("INSERT INTO processing_jobs (job_type, event_id) VALUES ('VERIFY_EVENT', :id)")
                .param("id", eventId)
                .update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
