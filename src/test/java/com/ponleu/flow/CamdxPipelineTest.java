package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.config.CamdxProperties;
import com.ponleu.enums.SourceCode;
import com.ponleu.support.ApiClient;
import com.ponleu.support.IntegrationTest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class CamdxPipelineTest extends IntegrationTest {

    private final Map<String, Long> officerOf = new LinkedHashMap<>();
    private Long secondOfficerOf010201;
    private String rootToken;

    private record TaskRow(Long id, String type, String priority, String status, String matchResult, String differingFields,
                           String communeCode, Long officerId, String unassignedReason, String householdId, String ruleCode,
                           String outcome, Long previousTaskId) {
    }

    @BeforeEach
    void setUp() {
        clearCaseData();
        rootToken = rootToken();
        for (String commune : List.of("010201", "010202", "020101", "020102", "170101", "170102", "220101", "220103", "240101", "240102")) {
            officerOf.put(commune, createOfficer(rootToken, unique("o" + commune), List.of(commune)));
        }
        secondOfficerOf010201 = createOfficer(rootToken, unique("o010201"), List.of("010201"));
    }

    @Test
    void turnsTheMinistryPushesIntoAssignedTasks() {
        ApiClient.Response households = pushFile(SourceCode.IDPOOR, "idpoor/01-households.json");
        assertThat(households.status()).isEqualTo(202);
        assertThat(households.data().path("accepted").asInt()).isEqualTo(15);

        ApiClient.Response returnees = pushFile(SourceCode.MLVT, "mlvt/01-returnees.json");
        assertThat(returnees.status()).isEqualTo(202);
        assertThat(returnees.data().path("received").asInt()).isEqualTo(21);
        assertThat(returnees.data().path("accepted").asInt()).isEqualTo(20);
        assertThat(returnees.data().path("duplicates").asInt()).isEqualTo(1);
        assertThat(returnees.data().path("rejected").size()).isZero();
        drainJobs();

        assertTask("RET001", "REASSESSMENT", "URGENT", "MATCHED", "010201", null);
        assertTask("RET002", "REASSESSMENT", "URGENT", "MATCHED", "010202", null);
        assertThat(task("RET003").id()).isEqualTo(task("RET002").id());
        assertTask("RET005", "REASSESSMENT", "HIGH", "MATCHED", "020102", null);
        assertTask("RET007", "REASSESSMENT", "URGENT", "MATCHED", "170102", null);
        assertTask("RET008", "REASSESSMENT", "HIGH", "MATCHED", "220101", null);
        assertTask("RET009", "INITIAL_ASSESSMENT", "HIGH", "NO_IDPOOR_DATA", "220103", null);
        assertTask("RET010", "DATA_VERIFICATION", "MEDIUM", "NOT_CHECKED", "240101", "MISSING_NATIONAL_ID");
        assertTask("RET011", "REASSESSMENT", "URGENT", "MATCHED", "240102", null);
        assertTask("RET014", "REASSESSMENT", "URGENT", "MATCHED", "020101", null);
        assertTask("RET015", "REASSESSMENT", "HIGH", "MATCHED", "020102", null);
        assertTask("RET016", "REASSESSMENT", "URGENT", "MATCHED", null, "UNKNOWN_COMMUNE");
        assertTask("RET017", "INITIAL_ASSESSMENT", "HIGH", "NO_IDPOOR_DATA", "120101", "NO_OFFICER_FOR_COMMUNE");
        assertTask("RET018", "INITIAL_ASSESSMENT", "HIGH", "NO_IDPOOR_DATA", null, "MISSING_LOCATION");
        assertTask("RET019", "REASSESSMENT", "HIGH", "MATCHED", "010201", null);
        assertTask("RET020", "INITIAL_ASSESSMENT", "HIGH", "NO_IDPOOR_DATA", "010201", null);
        for (String noTask : List.of("RET004", "RET006", "RET012", "RET013")) {
            assertThat(taskCount(noTask)).as(noTask).isZero();
        }
        assertThat(count("SELECT count(*) FROM tasks")).isEqualTo(15);
        assertThat(count("SELECT count(*) FROM task_returnees")).isEqualTo(16);
        assertThat(count("SELECT count(*) FROM person_documents")).isEqualTo(57);
        assertThat(jdbc.sql("SELECT file_name FROM images").query(String.class).list()).hasSize(57)
                .allSatisfy(fileName -> assertThat(imageFile(fileName)).isRegularFile());
        assertThat(openTasksOf(officerOf.get("010201")) + openTasksOf(secondOfficerOf010201)).isEqualTo(3);
        assertThat(openTasksOf(officerOf.get("010201"))).isPositive();
        assertThat(openTasksOf(secondOfficerOf010201)).isPositive();

        assertThat(pushFile(SourceCode.IDPOOR, "idpoor/02-late-household.json").status()).isEqualTo(202);
        drainJobs();
        assertThat(task("RET009").matchResult()).isEqualTo("MATCHED");
        assertThat(task("RET009").type()).isEqualTo("REASSESSMENT");
        assertThat(task("RET009").householdId()).isEqualTo("HH009");
        assertThat(actions("RET009")).contains("MATCH_UPDATED");

        ApiClient.Response updates = pushFile(SourceCode.MLVT, "mlvt/02-updates.json");
        assertThat(updates.data().path("accepted").asInt()).isEqualTo(3);
        assertThat(updates.data().path("duplicates").asInt()).isEqualTo(1);
        drainJobs();
        assertThat(actions("RET001")).contains("RECEIVED_AGAIN");
        assertThat(remarks("RET005", "DATA_UPDATED")).contains("phone");
        assertTask("RET007", "REASSESSMENT", "URGENT", "DETAILS_DIFFER", "170101", null);
        assertThat(task("RET007").differingFields()).isEqualTo("communeCode");
        assertTask("RET004", "REASSESSMENT", "MEDIUM", "MATCHED", "020101", null);
        assertThat(count("SELECT count(*) FROM images")).isEqualTo(count("SELECT count(*) FROM person_documents"));

        ApiClient.Response replay = pushFile(SourceCode.MLVT, "mlvt/01-returnees.json");
        assertThat(replay.status()).isEqualTo(200);
        assertThat(replay.code()).isEqualTo("TRANSACTION_ALREADY_PROCESSED");
        assertThat(count("SELECT count(*) FROM tasks")).isEqualTo(16);
        assertThat(count("SELECT count(*) FROM processing_jobs WHERE status <> 'SUCCEEDED'")).isZero();
    }

    @Test
    void rejectsUnsignedPushesAndInvalidRecordsOneByOne() {
        assertThat(pushBytes(client(SourceCode.MLVT), "{}".getBytes(), clock.instant().getEpochSecond(), false).code()).isEqualTo("INVALID_SIGNATURE");
        assertThat(pushBytes(client(SourceCode.MLVT), "{}".getBytes(), clock.instant().getEpochSecond() - 3600, true).code()).isEqualTo("INVALID_SIGNATURE");
        CamdxProperties.Client stranger = new CamdxProperties.Client("KH/TEST/UNKNOWN/system", SourceCode.MLVT, "test-only-unknown-secret-with-enough-length");
        assertThat(pushBytes(stranger, "{}".getBytes(), clock.instant().getEpochSecond(), true).code()).isEqualTo("UNKNOWN_CLIENT");
        CamdxProperties.Client idpoor = client(SourceCode.IDPOOR);
        CamdxProperties.Client mlvtSignedWithIdpoorSecret = new CamdxProperties.Client(client(SourceCode.MLVT).clientId(), SourceCode.MLVT, idpoor.secret());
        assertThat(pushBytes(mlvtSignedWithIdpoorSecret, "{}".getBytes(), clock.instant().getEpochSecond(), true).code()).isEqualTo("INVALID_SIGNATURE");

        Map<String, Object> valid = Map.of("recordId", "RET900", "fullNameKh", "សុខ", "fullNameEn", "Test Person", "sex", "F",
                "returnDate", "2026-11-25", "returnFrom", "TH", "returnReason", "JOB_LOSS", "employmentStatus", "UNEMPLOYED",
                "updatedAt", "2026-11-25T10:00:00+07:00");
        Map<String, Object> badSex = new LinkedHashMap<>(valid);
        badSex.put("recordId", "RET901");
        badSex.put("sex", "X");
        Map<String, Object> badImage = new LinkedHashMap<>(valid);
        badImage.put("recordId", "RET902");
        badImage.put("photo", Map.of("contentType", "image/jpeg", "data", "bm90IGFuIGltYWdl"));
        ApiClient.Response response = pushJson(SourceCode.MLVT, Map.of("transactionId", unique("CAMDX-TEST"), "sentAt", "2026-11-25T10:00:00+07:00",
                "records", List.of(valid, badSex, badImage)));

        assertThat(response.status()).isEqualTo(202);
        assertThat(response.data().path("accepted").asInt()).isEqualTo(1);
        JsonNode rejected = response.data().path("rejected");
        assertThat(rejected.size()).isEqualTo(2);
        assertThat(rejected.get(0).path("reference").asString()).isEqualTo("RET901");
        assertThat(rejected.get(0).path("errors").get(0).path("field").asString()).isEqualTo("sex");
        assertThat(rejected.get(1).path("errors").get(0).path("field").asString()).isEqualTo("photo.data");
    }

    @Test
    void showsOfficersTheirTasksInClearAndAdminsMasked() {
        pushFile(SourceCode.IDPOOR, "idpoor/01-households.json");
        pushFile(SourceCode.MLVT, "mlvt/01-returnees.json");
        drainJobs();
        Long taskId = task("RET005").id();
        String officerToken = api().login(username(officerOf.get("020102")), OFFICER_PASSWORD);

        ApiClient.Response mine = api().get("/api/v1/tasks?filter[assignee]=me", officerToken);
        assertThat(mine.meta().path("total").asInt()).isEqualTo(2);
        assertThat(mine.data().get(0).path("priority").asString()).isEqualTo("HIGH");

        JsonNode detail = api().get("/api/v1/tasks/" + taskId, officerToken).data();
        assertThat(detail.path("personDataMasked").asBoolean()).isFalse();
        assertThat(detail.path("representative").path("fullNameEn").asString()).isEqualTo("Chea Srey Mom");
        assertThat(detail.path("representative").path("phone").asString()).isEqualTo("012345605");
        assertThat(detail.path("household").path("flags").toString()).contains("FEMALE_HEADED", "CHILD_MEMBER");
        assertThat(detail.path("return").path("mlvtRecordId").asString()).isEqualTo("RET005");
        assertThat(detail.path("household").path("members").get(0).path("isRepresentative").asBoolean()).isTrue();
        assertThat(detail.path("matchEvidence").toString()).contains("\"field\":\"dateOfBirth\",\"result\":\"SAME\"");
        assertThat(api().get("/api/v1/tasks/" + task("RET001").id(), officerToken).code()).isEqualTo("TASK_NOT_FOUND");

        ApiClient.BinaryResponse photo = api().getBytes("/api/v1/tasks/" + taskId + "/documents/NATIONAL_ID_FRONT", officerToken);
        assertThat(photo.status()).isEqualTo(200);
        assertThat(photo.contentType()).isEqualTo("image/jpeg");
        assertThat(photo.cacheControl()).isEqualTo("no-store");

        JsonNode masked = api().get("/api/v1/tasks/" + taskId, rootToken).data();
        assertThat(masked.path("personDataMasked").asBoolean()).isTrue();
        assertThat(masked.path("representative").path("fullNameEn").asString()).isEqualTo("C*** S*** M**");
        assertThat(masked.path("representative").path("dateOfBirth").isNull()).isTrue();
        assertThat(api().getBytes("/api/v1/tasks/" + taskId + "/documents/PHOTO", rootToken).status()).isEqualTo(403);

        JsonNode summary = api().get("/api/v1/tasks/summary", rootToken).data();
        assertThat(summary.path("PENDING").asInt()).isEqualTo(15);
        assertThat(summary.path("unassigned").asInt()).isEqualTo(4);
        JsonNode queue = api().get("/api/v1/tasks?filter[assignee]=none", rootToken).data();
        assertThat(StreamSupport.stream(queue.spliterator(), false).map(item -> item.path("unassignedReason").asString()).collect(Collectors.toSet()))
                .containsExactlyInAnyOrder("MISSING_NATIONAL_ID", "UNKNOWN_COMMUNE", "NO_OFFICER_FOR_COMMUNE", "MISSING_LOCATION");
    }

    @Test
    void movesTasksWhenAdminsChangeCommunesOrAssignByHand() {
        pushFile(SourceCode.IDPOOR, "idpoor/01-households.json");
        pushFile(SourceCode.MLVT, "mlvt/01-returnees.json");
        drainJobs();

        assertThat(api().delete("/api/v1/users/" + officerOf.get("010202") + "/communes/010202", rootToken).status()).isEqualTo(200);
        assertThat(task("RET002").unassignedReason()).isEqualTo("NO_OFFICER_FOR_COMMUNE");
        assertThat(api().post("/api/v1/users/" + officerOf.get("010202") + "/communes", rootToken,
                Map.of("communeCodes", List.of("010202", "120101"))).status()).isEqualTo(200);
        assertThat(task("RET002").officerId()).isEqualTo(officerOf.get("010202"));
        assertThat(task("RET017").officerId()).isEqualTo(officerOf.get("010202"));

        Long officer020102 = officerOf.get("020102");
        assertThat(api().patch("/api/v1/users/" + officer020102, rootToken, Map.of("active", false)).status()).isEqualTo(200);
        assertThat(task("RET005").unassignedReason()).isEqualTo("NO_OFFICER_FOR_COMMUNE");
        assertThat(api().patch("/api/v1/users/" + officer020102, rootToken, Map.of("active", true)).status()).isEqualTo(200);
        assertThat(task("RET005").officerId()).isEqualTo(officer020102);
        assertThat(task("RET015").officerId()).isEqualTo(officer020102);

        Long missingLocation = task("RET018").id();
        ApiClient.Response manual = api().put("/api/v1/tasks/" + missingLocation + "/assignee", rootToken,
                Map.of("officerId", officerOf.get("240101")));
        assertThat(manual.code()).isEqualTo("TASK_ASSIGNED");
        assertThat(task("RET018").officerId()).isEqualTo(officerOf.get("240101"));
        ApiClient.Response wrongCommune = api().put("/api/v1/tasks/" + task("RET016").id() + "/assignee", rootToken,
                Map.of("officerId", officerOf.get("240101"), "communeCode", "010201"));
        assertThat(wrongCommune.code()).isEqualTo("OFFICER_NOT_IN_COMMUNE");

        JsonNode overview = api().get("/api/v1/commune-assignments?filter[districtCode]=0102", rootToken).data();
        JsonNode banteayNeang = StreamSupport.stream(overview.spliterator(), false)
                .filter(row -> row.path("commune").path("code").asString().equals("010201")).findFirst().orElseThrow();
        assertThat(banteayNeang.path("officers").size()).isEqualTo(2);
        assertThat(banteayNeang.path("openTasks").asInt()).isEqualTo(3);
    }

    @Test
    void runsTheRulesAgainWhenNewDataArrives() {
        pushJson(SourceCode.MLVT, Map.of("transactionId", unique("CAMDX-MLVT"), "sentAt", "2026-11-28T10:00:00+07:00", "records", List.of(
                returneeRecord("RET801", "200000000001", "Late Elder", "1994-01-01", "UNEMPLOYED", "2026-11-25", "2026-11-28T10:00:00+07:00"),
                returneeRecord("RET802", "200000000002", "Late Fine", "1990-01-01", null, "2026-11-25", "2026-11-28T10:00:00+07:00"),
                returneeRecord("RET803", "200000000003", "Has Work", "1992-01-01", "EMPLOYED", "2026-11-25", "2026-11-28T10:00:00+07:00"))));
        drainJobs();
        assertTask("RET801", "INITIAL_ASSESSMENT", "HIGH", "NO_IDPOOR_DATA", "010201", null);
        assertTask("RET802", "INITIAL_ASSESSMENT", "HIGH", "NO_IDPOOR_DATA", "010201", null);
        assertThat(taskCount("RET803")).isZero();

        pushJson(SourceCode.IDPOOR, Map.of("transactionId", unique("CAMDX-IDPOOR"), "sentAt", "2026-11-29T09:00:00+07:00", "records", List.of(
                household("HH801", "NOT_REGISTERED", null, Map.of("status", "NOT_ASSESSED"), "2026-11-29T09:00:00+07:00", List.of(
                        member("200000000001", "Late Elder", "M", "1994-01-01", "HEAD"),
                        member("200000000051", "Late Grandmother", "F", "1950-05-05", "PARENT"))),
                household("HH802", "REGISTERED", Map.of("status", "ACTIVE", "level", "POOR_2", "expiresOn", "2027-12-31"),
                        Map.of("status", "COMPLETED", "reference", "ASM802", "lastAssessedOn", "2026-11-28"), "2026-11-29T09:00:00+07:00", List.of(
                        member("200000000002", "Late Fine", "M", "1990-01-01", "HEAD"))))));
        drainJobs();

        assertTask("RET801", "REASSESSMENT", "URGENT", "MATCHED", "010201", null);
        assertThat(actions("RET801")).contains("MATCH_UPDATED", "DECISION_UPDATED");
        TaskRow stillPending = task("RET802");
        assertThat(stillPending.status()).isEqualTo("PENDING");
        assertThat(stillPending.ruleCode()).isEqualTo("INCOME_LOST");
        assertThat(remarks("RET802", "DECISION_UPDATED")).startsWith("A visit may no longer be needed: IDPOOR_UP_TO_DATE");

        pushJson(SourceCode.MLVT, Map.of("transactionId", unique("CAMDX-MLVT"), "sentAt", "2026-12-06T10:00:00+07:00", "records", List.of(
                returneeRecord("RET802", "200000000002", "Late Fine", "1990-01-01", "UNEMPLOYED", "2026-12-05", "2026-12-06T10:00:00+07:00"))));
        drainJobs();
        assertTask("RET802", "REASSESSMENT", "MEDIUM", "MATCHED", "010201", null);
        assertThat(taskCount("RET802")).isEqualTo(1);

        pushJson(SourceCode.MLVT, Map.of("transactionId", unique("CAMDX-MLVT"), "sentAt", "2026-12-07T10:00:00+07:00", "records", List.of(
                returneeRecord("RET802", "200000000002", "Late Fine", "1990-01-01", "EMPLOYED", "2026-12-05", "2026-12-07T10:00:00+07:00"))));
        drainJobs();
        assertThat(task("RET802").status()).isEqualTo("PENDING");
        assertThat(remarks("RET802", "DECISION_UPDATED")).contains("STILL_EMPLOYED");

        jdbc.sql("UPDATE tasks SET status = 'IN_PROGRESS' WHERE id = :id").param("id", task("RET801").id()).update();
        long notesBefore = actions("RET801").stream().filter("DECISION_UPDATED"::equals).count();
        pushJson(SourceCode.IDPOOR, Map.of("transactionId", unique("CAMDX-IDPOOR"), "sentAt", "2026-12-01T09:00:00+07:00", "records", List.of(
                household("HH801", "REGISTERED", Map.of("status", "ACTIVE", "level", "POOR_1", "expiresOn", "2027-12-31"),
                        Map.of("status", "COMPLETED", "reference", "ASM801", "lastAssessedOn", "2026-11-30"), "2026-12-01T09:00:00+07:00", List.of(
                        member("200000000001", "Late Elder", "M", "1994-01-01", "HEAD"),
                        member("200000000051", "Late Grandmother", "F", "1950-05-05", "PARENT"))))));
        drainJobs();
        TaskRow started = task("RET801");
        assertThat(started.status()).isEqualTo("IN_PROGRESS");
        assertThat(started.type()).isEqualTo("REASSESSMENT");
        assertThat(actions("RET801").stream().filter("DECISION_UPDATED"::equals).count()).isEqualTo(notesBefore);
    }

    private static Map<String, Object> returneeRecord(String recordId, String nationalId, String fullNameEn, String dateOfBirth, String employment,
                                                      String returnDate, String updatedAt) {
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("recordId", recordId);
        record.put("nationalId", nationalId);
        record.put("fullNameKh", "សាកល្បង");
        record.put("fullNameEn", fullNameEn);
        record.put("sex", "M");
        record.put("dateOfBirth", dateOfBirth);
        record.put("returnDate", returnDate);
        record.put("returnFrom", "TH");
        record.put("returnReason", "JOB_LOSS");
        record.put("employmentStatus", employment);
        record.put("address", Map.of("provinceCode", "01", "districtCode", "0102", "communeCode", "010201", "villageCode", "01020101"));
        record.put("updatedAt", updatedAt);
        return record;
    }

    private static Map<String, Object> household(String householdId, String registration, Map<String, String> equityCard,
                                                 Map<String, String> assessment, String updatedAt, List<Map<String, Object>> members) {
        Map<String, Object> household = new LinkedHashMap<>();
        household.put("householdId", householdId);
        household.put("registrationStatus", registration);
        household.put("registrationUnit", "HOUSEHOLD");
        household.put("equityCard", equityCard);
        household.put("assessment", assessment);
        household.put("address", Map.of("provinceCode", "01", "districtCode", "0102", "communeCode", "010201", "villageCode", "01020101"));
        household.put("members", members);
        household.put("updatedAt", updatedAt);
        return household;
    }

    private static Map<String, Object> member(String nationalId, String fullNameEn, String sex, String dateOfBirth, String relationship) {
        return Map.of("nationalId", nationalId, "fullNameEn", fullNameEn, "sex", sex, "dateOfBirth", dateOfBirth,
                "relationshipToHead", relationship, "maritalStatus", "MARRIED", "disability", "NONE", "vitalStatus", "ALIVE");
    }

    private void assertTask(String recordId, String type, String priority, String matchResult, String communeCode, String unassignedReason) {
        TaskRow task = task(recordId);
        assertThat(task.type()).as(recordId + " type").isEqualTo(type);
        assertThat(task.priority()).as(recordId + " priority").isEqualTo(priority);
        assertThat(task.status()).as(recordId + " status").isEqualTo("PENDING");
        assertThat(task.matchResult()).as(recordId + " match").isEqualTo(matchResult);
        assertThat(task.communeCode()).as(recordId + " commune").isEqualTo(communeCode);
        assertThat(task.unassignedReason()).as(recordId + " unassigned reason").isEqualTo(unassignedReason);
        if (unassignedReason == null) {
            List<Long> allowed = "010201".equals(communeCode) ? List.of(officerOf.get("010201"), secondOfficerOf010201) : List.of(officerOf.get(communeCode));
            assertThat(allowed).as(recordId + " officer").contains(task.officerId());
        } else {
            assertThat(task.officerId()).as(recordId + " officer").isNull();
        }
    }

    private TaskRow task(String recordId) {
        return jdbc.sql("""
                        SELECT t.id, t.task_type, t.priority, t.status, t.match_result, t.differing_fields, t.commune_code,
                               t.assigned_officer_id, t.unassigned_reason, h.household_id, t.rule_code, t.outcome, t.previous_task_id
                        FROM tasks t
                        JOIN task_returnees tr ON tr.task_id = t.id
                        JOIN mlvt_returnees r ON r.id = tr.mlvt_returnee_id
                        LEFT JOIN idpoor_households h ON h.id = t.idpoor_household_id
                        WHERE r.record_id = :recordId
                        ORDER BY t.created_at DESC, t.id DESC
                        LIMIT 1
                        """)
                .param("recordId", recordId)
                .query((row, index) -> new TaskRow(row.getLong(1), row.getString(2), row.getString(3), row.getString(4), row.getString(5),
                        row.getString(6), row.getString(7), row.getObject(8, Long.class), row.getString(9), row.getString(10),
                        row.getString(11), row.getString(12), row.getObject(13, Long.class)))
                .single();
    }

    private long taskCount(String recordId) {
        return jdbc.sql("SELECT count(*) FROM task_returnees tr JOIN mlvt_returnees r ON r.id = tr.mlvt_returnee_id WHERE r.record_id = :recordId")
                .param("recordId", recordId).query(Long.class).single();
    }

    private List<String> actions(String recordId) {
        return jdbc.sql("SELECT action FROM task_activities WHERE task_id = :taskId ORDER BY id")
                .param("taskId", task(recordId).id()).query(String.class).list();
    }

    private String remarks(String recordId, String action) {
        return String.join(" | ", jdbc.sql("SELECT remarks FROM task_activities WHERE task_id = :taskId AND action = :action ORDER BY id")
                .param("taskId", task(recordId).id()).param("action", action).query(String.class).list());
    }

    private long openTasksOf(Long officerId) {
        return jdbc.sql("SELECT count(*) FROM tasks WHERE assigned_officer_id = :officerId AND status <> 'COMPLETED'")
                .param("officerId", officerId).query(Long.class).single();
    }

    private String username(Long userId) {
        return jdbc.sql("SELECT username FROM users WHERE id = :id").param("id", userId).query(String.class).single();
    }

    private long count(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
