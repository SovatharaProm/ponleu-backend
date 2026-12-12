package com.ponleu.migration;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.enums.AssessmentStatus;
import com.ponleu.enums.AuditAction;
import com.ponleu.enums.AuditOutcome;
import com.ponleu.enums.AuditResource;
import com.ponleu.enums.DisabilityLevel;
import com.ponleu.enums.DocumentType;
import com.ponleu.enums.EmploymentStatus;
import com.ponleu.enums.ExchangeDirection;
import com.ponleu.enums.ExchangeOutcome;
import com.ponleu.enums.EquityCardLevel;
import com.ponleu.enums.EquityCardStatus;
import com.ponleu.enums.HoldReason;
import com.ponleu.enums.JobStatus;
import com.ponleu.enums.JobType;
import com.ponleu.enums.MaritalStatus;
import com.ponleu.enums.MatchResult;
import com.ponleu.enums.Priority;
import com.ponleu.enums.RegistrationStatus;
import com.ponleu.enums.RegistrationUnit;
import com.ponleu.enums.RelationshipToHead;
import com.ponleu.enums.ReturnReason;
import com.ponleu.enums.Role;
import com.ponleu.enums.RuleCode;
import com.ponleu.enums.SessionRevokeReason;
import com.ponleu.enums.Sex;
import com.ponleu.enums.AreaLevel;
import com.ponleu.enums.CommuneMatch;
import com.ponleu.enums.ShockEventType;
import com.ponleu.enums.SourceCode;
import com.ponleu.enums.SyncRunStatus;
import com.ponleu.enums.SyncTrigger;
import com.ponleu.enums.SubmissionStatus;
import com.ponleu.enums.TaskActivityAction;
import com.ponleu.enums.TaskOutcome;
import com.ponleu.enums.TaskStatus;
import com.ponleu.enums.TaskType;
import com.ponleu.enums.UnassignedReason;
import com.ponleu.enums.VillageValidationStatus;
import com.ponleu.enums.VitalStatus;
import com.ponleu.support.IntegrationTest;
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
                Arguments.of("users_role_check", Role.class),
                Arguments.of("villages_validation_status_check", VillageValidationStatus.class),
                Arguments.of("auth_sessions_revoke_reason_check", SessionRevokeReason.class),
                Arguments.of("access_audit_logs_action_check", AuditAction.class),
                Arguments.of("access_audit_logs_resource_type_check", AuditResource.class),
                Arguments.of("access_audit_logs_outcome_check", AuditOutcome.class),
                Arguments.of("mlvt_returnees_sex_check", Sex.class),
                Arguments.of("mlvt_returnees_return_reason_check", ReturnReason.class),
                Arguments.of("mlvt_returnees_employment_status_check", EmploymentStatus.class),
                Arguments.of("person_documents_document_type_check", DocumentType.class),
                Arguments.of("idpoor_households_registration_status_check", RegistrationStatus.class),
                Arguments.of("idpoor_households_registration_unit_check", RegistrationUnit.class),
                Arguments.of("idpoor_households_card_status_check", EquityCardStatus.class),
                Arguments.of("idpoor_households_card_level_check", EquityCardLevel.class),
                Arguments.of("idpoor_households_assessment_status_check", AssessmentStatus.class),
                Arguments.of("idpoor_household_members_sex_check", Sex.class),
                Arguments.of("idpoor_household_members_relationship_to_head_check", RelationshipToHead.class),
                Arguments.of("idpoor_household_members_marital_status_check", MaritalStatus.class),
                Arguments.of("idpoor_household_members_disability_check", DisabilityLevel.class),
                Arguments.of("idpoor_household_members_vital_status_check", VitalStatus.class),
                Arguments.of("tasks_task_type_check", TaskType.class),
                Arguments.of("tasks_priority_check", Priority.class),
                Arguments.of("tasks_rule_code_check", RuleCode.class),
                Arguments.of("tasks_status_check", TaskStatus.class),
                Arguments.of("tasks_hold_reason_check", HoldReason.class),
                Arguments.of("tasks_outcome_check", TaskOutcome.class),
                Arguments.of("tasks_match_result_check", MatchResult.class),
                Arguments.of("tasks_unassigned_reason_check", UnassignedReason.class),
                Arguments.of("task_activities_action_check", TaskActivityAction.class),
                Arguments.of("task_activities_from_status_check", TaskStatus.class),
                Arguments.of("task_activities_to_status_check", TaskStatus.class),
                Arguments.of("processing_jobs_job_type_check", JobType.class),
                Arguments.of("submissions_target_check", SourceCode.class),
                Arguments.of("submissions_status_check", SubmissionStatus.class),
                Arguments.of("exchange_logs_direction_check", ExchangeDirection.class),
                Arguments.of("exchange_logs_outcome_check", ExchangeOutcome.class),
                Arguments.of("processing_jobs_status_check", JobStatus.class),
                Arguments.of("source_areas_level_check", AreaLevel.class),
                Arguments.of("source_areas_commune_match_check", CommuneMatch.class),
                Arguments.of("shock_events_event_type_check", ShockEventType.class),
                Arguments.of("shock_events_commune_match_check", CommuneMatch.class),
                Arguments.of("sync_runs_trigger_type_check", SyncTrigger.class),
                Arguments.of("sync_runs_status_check", SyncRunStatus.class));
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
