package com.ponleu.migration;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.audit.AuditAction;
import com.ponleu.audit.AuditOutcome;
import com.ponleu.audit.AuditResource;
import com.ponleu.geography.VillageValidationStatus;
import com.ponleu.identity.Role;
import com.ponleu.identity.SessionRevokeReason;
import com.ponleu.ingestion.EmploymentStatus;
import com.ponleu.ingestion.EventType;
import com.ponleu.ingestion.IngestionChannel;
import com.ponleu.ingestion.ProcessingStatus;
import com.ponleu.ingestion.QuarantineReason;
import com.ponleu.integration.ExchangeDirection;
import com.ponleu.integration.ExchangeStatus;
import com.ponleu.job.JobStatus;
import com.ponleu.job.JobType;
import com.ponleu.referral.HistoryAction;
import com.ponleu.referral.Priority;
import com.ponleu.referral.ReferralStatus;
import com.ponleu.referral.ReferralType;
import com.ponleu.referral.ResolutionReason;
import com.ponleu.source.IngestionMode;
import com.ponleu.source.SourceKind;
import com.ponleu.support.IntegrationTest;
import com.ponleu.verification.AssessmentStatus;
import com.ponleu.verification.EquityCardStatus;
import com.ponleu.verification.IdentityMatchStatus;
import com.ponleu.verification.RegistrationStatus;
import com.ponleu.verification.VerificationStatus;
import java.util.Arrays;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class EnumSchemaConsistencyTest extends IntegrationTest {

    private static final Pattern ALLOWED_VALUE = Pattern.compile("'([^']+)'::text");

    static Stream<Arguments> constraints() {
        return Stream.of(
                Arguments.of("users_role_chk", Role.class),
                Arguments.of("villages_validation_status_chk", VillageValidationStatus.class),
                Arguments.of("auth_sessions_revoke_reason_chk", SessionRevokeReason.class),
                Arguments.of("data_sources_kind_chk", SourceKind.class),
                Arguments.of("data_sources_mode_chk", IngestionMode.class),
                Arguments.of("vulnerability_events_channel_chk", IngestionChannel.class),
                Arguments.of("vulnerability_events_type_chk", EventType.class),
                Arguments.of("vulnerability_events_employment_chk", EmploymentStatus.class),
                Arguments.of("vulnerability_events_status_chk", ProcessingStatus.class),
                Arguments.of("vulnerability_events_quarantine_reason_chk", QuarantineReason.class),
                Arguments.of("coverage_checks_identity_chk", IdentityMatchStatus.class),
                Arguments.of("coverage_checks_registration_chk", RegistrationStatus.class),
                Arguments.of("coverage_checks_equity_card_chk", EquityCardStatus.class),
                Arguments.of("coverage_checks_assessment_chk", AssessmentStatus.class),
                Arguments.of("coverage_checks_verification_chk", VerificationStatus.class),
                Arguments.of("mlvt_returnees_employment_chk", EmploymentStatus.class),
                Arguments.of("idpoor_household_statuses_identity_chk", IdentityMatchStatus.class),
                Arguments.of("idpoor_household_statuses_registration_chk", RegistrationStatus.class),
                Arguments.of("idpoor_household_statuses_equity_card_chk", EquityCardStatus.class),
                Arguments.of("idpoor_household_statuses_assessment_chk", AssessmentStatus.class),
                Arguments.of("referrals_type_chk", ReferralType.class),
                Arguments.of("referrals_priority_chk", Priority.class),
                Arguments.of("referrals_status_chk", ReferralStatus.class),
                Arguments.of("referrals_resolution_reason_chk", ResolutionReason.class),
                Arguments.of("referral_history_action_chk", HistoryAction.class),
                Arguments.of("exchange_logs_direction_chk", ExchangeDirection.class),
                Arguments.of("exchange_logs_status_chk", ExchangeStatus.class),
                Arguments.of("processing_jobs_type_chk", JobType.class),
                Arguments.of("processing_jobs_status_chk", JobStatus.class),
                Arguments.of("access_audit_logs_action_chk", AuditAction.class),
                Arguments.of("access_audit_logs_resource_chk", AuditResource.class),
                Arguments.of("access_audit_logs_outcome_chk", AuditOutcome.class));
    }

    @ParameterizedTest(name = "{0} matches {1}")
    @MethodSource("constraints")
    void javaEnumMatchesDatabaseCheckConstraint(String constraint, Class<? extends Enum<?>> type) {
        String definition = jdbc.sql("SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = :name")
                .param("name", constraint)
                .query(String.class)
                .single();
        Set<String> allowed = ALLOWED_VALUE.matcher(definition).results().map(match -> match.group(1)).collect(Collectors.toSet());
        Set<String> declared = Arrays.stream(type.getEnumConstants()).map(Enum::name).collect(Collectors.toSet());
        assertThat(allowed).as(constraint).isEqualTo(declared);
    }
}
