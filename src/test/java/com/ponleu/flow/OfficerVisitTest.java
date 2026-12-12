package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.enums.SourceCode;
import com.ponleu.support.ApiClient;
import com.ponleu.support.IntegrationTest;
import com.ponleu.support.StubMinistries;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

class OfficerVisitTest extends IntegrationTest {

    private static final StubMinistries MINISTRIES = StubMinistries.start();
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F', 0};

    @DynamicPropertySource
    static void ministries(DynamicPropertyRegistry registry) {
        registry.add("ponleu.camdx.outbound.base-url", MINISTRIES::baseUrl);
    }

    private String rootToken;
    private String officerToken;
    private Long officerId;
    private String officerUsername;

    @BeforeEach
    void setUp() {
        clearCaseData();
        MINISTRIES.reset();
        rootToken = rootToken();
        officerUsername = unique("visit");
        officerId = createOfficer(rootToken, officerUsername, List.of("010201"));
        officerToken = api().login(officerUsername, OFFICER_PASSWORD);
        ingestFile(SourceCode.IDPOOR, "idpoor/01-households.json");
        ingestFile(SourceCode.MLVT, "mlvt/01-returnees.json");
        drainJobs();
    }

    @Test
    void completesAVisitAndSendsLabourTheJobSeekerProfile() {
        Long taskId = taskId("RET001");
        assertThat(allowed(taskId, officerToken)).containsExactly("START", "EDIT_VISIT", "CLOSE", "HAND_BACK");
        assertThat(allowed(taskId, rootToken)).containsExactly("ASSIGN");
        assertThat(post(taskId, "complete").code()).isEqualTo("INVALID_TRANSITION");
        assertThat(post(taskId, "start").data().path("status").asString()).isEqualTo("IN_PROGRESS");
        assertThat(allowed(taskId, officerToken)).containsExactly("HOLD", "EDIT_VISIT", "CLOSE", "HAND_BACK");

        JsonNode visit = api().get(path(taskId, "visit"), officerToken).data();
        assertThat(visit.path("householdFound").asBoolean()).isTrue();
        assertThat(visit.path("idpoor").path("standing").asString()).isEqualTo("REGISTERED");
        assertThat(visit.path("idpoor").path("referralAllowed").asBoolean()).isFalse();
        assertThat(visit.path("form").path("household").path("householdId").asString()).isEqualTo("HH001");
        assertThat(visit.path("form").path("household").path("members").size()).isEqualTo(3);

        Map<String, Object> form = form(visit);
        @SuppressWarnings("unchecked")
        Map<String, Object> returnee = (Map<String, Object>) form.get("returnee");
        returnee.put("employmentStatus", "EMPLOYED");
        returnee.put("phone", "098111222");
        members(form).add(member("100000000002", "Chan Mealea", "F", "1999-09-09", "CHILD_IN_LAW"));
        form.put("skills", List.of(Map.of("code", "OTHER", "yearsExperience", 1)));
        assertThat(api().put(path(taskId, "visit"), officerToken, form).code()).isEqualTo("VALIDATION_FAILED");
        form.put("skills", List.of(Map.of("code", "PLUMBER", "yearsExperience", 3), Map.of("code", "OTHER", "otherText", "Welding")));
        form.put("idpoorReferral", Map.of("reason", "Income dropped after the job loss"));
        assertThat(api().put(path(taskId, "visit"), officerToken, form).code()).isEqualTo("IDPOOR_REFERRAL_NOT_ALLOWED");
        form.remove("idpoorReferral");
        ApiClient.Response saved = api().put(path(taskId, "visit"), officerToken, form);
        assertThat(saved.code()).isEqualTo("VISIT_SAVED");
        assertThat(saved.data().path("warnings").size()).isEqualTo(1);

        assertThat(post(taskId, "complete").code()).isEqualTo("VISIT_PHOTO_REQUIRED");
        assertThat(api().postFile(path(taskId, "visit/photo"), officerToken, "file", "visit.jpg", "image/jpeg", "not a photo".getBytes()).code())
                .isEqualTo("INVALID_PHOTO");
        assertThat(api().postFile(path(taskId, "visit/photo"), officerToken, "file", "visit.jpg", "image/jpeg", JPEG).data().path("hasPhoto").asBoolean())
                .isTrue();
        assertThat(allowed(taskId, officerToken)).containsExactly("HOLD", "EDIT_VISIT", "COMPLETE", "CLOSE", "HAND_BACK");
        assertThat(post(taskId, "complete").code()).isEqualTo("TASK_COMPLETED");
        drainJobs();

        JsonNode detail = api().get("/api/v1/tasks/" + taskId, officerToken).data();
        assertThat(detail.path("status").asString()).isEqualTo("COMPLETED");
        assertThat(detail.path("outcome").asString()).isEqualTo("VISITED");
        assertThat(detail.path("submissions").size()).isEqualTo(1);
        assertThat(detail.path("submissions").toString()).contains("\"status\":\"SENT\"", "\"ministry\":\"MLVT\"");
        assertThat(detail.path("visit").path("hasPhoto").asBoolean()).isTrue();
        assertThat(detail.path("allowedActions").size()).isZero();
        assertThat(allowed(taskId, rootToken)).isEmpty();

        assertThat(MINISTRIES.received()).hasSize(1);
        StubMinistries.Received labour = MINISTRIES.received().getFirst();
        assertThat(labour.path()).contains("mlvt");
        assertThat(labour.apiKey()).isEqualTo(camdx.outbound().apiKey());
        assertThat(labour.client()).isEqualTo(camdx.outbound().clientId());
        assertThat(labour.body()).contains("\"recordId\":\"RET001\"", "\"employmentStatus\":\"EMPLOYED\"", "098111222", "PLUMBER", "Welding",
                "\"field\":\"phone\"", "\"recordType\":\"JOB_SEEKER_PROFILE\"", "\"isco08\":\"7126\"",
                "\"occupation\":\"Plumbers and pipe fitters\"").doesNotContain("nationalIdCard", "\"photo\"");

        ApiClient.BinaryResponse photo = api().getBytes(path(taskId, "visit/photo"), officerToken);
        assertThat(photo.status()).isEqualTo(200);
        assertThat(photo.contentType()).isEqualTo("image/jpeg");
        assertThat(api().getBytes(path(taskId, "visit/photo"), rootToken).status()).isEqualTo(403);

        String logs = api().get("/api/v1/exchange-logs", rootToken).data().toString();
        assertThat(logs).contains("\"direction\":\"OUTBOUND\"", "\"outcome\":\"SENT\"", "\"direction\":\"INBOUND\"", "\"outcome\":\"ACCEPTED\"",
                "address.communeCode");
    }

    @Test
    void storesTheVisitPhotoAsAnEncryptedFileAndReplacesItOnRetake() throws IOException {
        Long taskId = taskId("RET001");
        post(taskId, "start");
        api().postFile(path(taskId, "visit/photo"), officerToken, "file", "visit.jpg", "image/jpeg", JPEG);
        String firstName = photoFileName(taskId);
        Path first = imageFile(firstName);
        assertThat(first).isRegularFile();
        assertThat(new String(Files.readAllBytes(first), StandardCharsets.ISO_8859_1)).doesNotContain(new String(JPEG, StandardCharsets.ISO_8859_1));

        byte[] retake = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F', 1};
        api().postFile(path(taskId, "visit/photo"), officerToken, "file", "retake.jpg", "image/jpeg", retake);
        assertThat(photoFileName(taskId)).isNotEqualTo(firstName);
        assertThat(imageFile(photoFileName(taskId))).isRegularFile();
        assertThat(first).doesNotExist();
        assertThat(jdbc.sql("SELECT count(*) FROM images WHERE file_name = ?").param(firstName).query(Long.class).single()).isZero();
        assertThat(api().getBytes(path(taskId, "visit/photo"), officerToken).body()).isEqualTo(retake);
    }

    @Test
    void resendsASubmissionThatFailedEveryRetry() {
        MINISTRIES.failing(true);
        Long taskId = taskId("RET001");
        post(taskId, "start");
        api().put(path(taskId, "visit"), officerToken, form(api().get(path(taskId, "visit"), officerToken).data()));
        api().postFile(path(taskId, "visit/photo"), officerToken, "file", "visit.jpg", "image/jpeg", JPEG);
        post(taskId, "complete");
        drainJobs();

        JsonNode failed = api().get("/api/v1/submissions?filter[status]=FAILED", rootToken).data();
        assertThat(failed.size()).isEqualTo(1);
        assertThat(actions(taskId)).contains("RESULTS_FAILED");
        assertThat(allowed(taskId, officerToken)).containsExactly("RESEND_SUBMISSION");

        MINISTRIES.failing(false);
        long submissionId = failed.get(0).path("id").asLong();
        assertThat(api().post("/api/v1/submissions/" + submissionId + "/resend", officerToken, Map.of()).code()).isEqualTo("SUBMISSION_QUEUED");
        drainJobs();
        assertThat(api().get("/api/v1/submissions?filter[status]=FAILED", rootToken).data().size()).isZero();
        assertThat(MINISTRIES.received()).hasSize(1);
        assertThat(api().post("/api/v1/submissions/" + submissionId + "/resend", rootToken, Map.of()).code()).isEqualTo("SUBMISSION_NOT_FAILED");
    }

    @Test
    void closesAndHandsBackTasks() {
        Long noIdpoorData = taskId("RET020");
        post(noIdpoorData, "start");
        JsonNode visit = api().get(path(noIdpoorData, "visit"), officerToken).data();
        assertThat(visit.path("householdFound").asBoolean()).isFalse();
        assertThat(visit.path("idpoor").path("standing").asString()).isEqualTo("NOT_REGISTERED");
        assertThat(visit.path("form").path("household").path("members").size()).isEqualTo(1);

        assertThat(api().post(path(noIdpoorData, "close"), officerToken, Map.of("outcome", "VISITED", "remarks", "x")).code()).isEqualTo("VALIDATION_FAILED");
        assertThat(api().post(path(noIdpoorData, "close"), officerToken,
                Map.of("outcome", "DUPLICATE", "remarks", "Same as Sok Dara", "duplicateOfTaskNumber", "TSK-99999999")).code())
                .isEqualTo("DUPLICATE_TASK_NOT_FOUND");
        String original = api().get("/api/v1/tasks/" + taskId("RET001"), officerToken).data().path("taskNumber").asString();
        assertThat(api().post(path(noIdpoorData, "close"), officerToken,
                Map.of("outcome", "DUPLICATE", "remarks", "Same as Sok Dara", "duplicateOfTaskNumber", original)).data().path("status").asString())
                .isEqualTo("COMPLETED");
        assertThat(api().get("/api/v1/tasks/" + noIdpoorData, officerToken).data().path("submissions").size()).isZero();

        Long other = taskId("RET019");
        post(other, "start");
        assertThat(api().post(path(other, "hold"), officerToken, Map.of("holdReason", "CANNOT_CONTACT", "remarks", "No answer twice")).data()
                .path("status").asString()).isEqualTo("ON_HOLD");
        assertThat(post(other, "resume").data().path("status").asString()).isEqualTo("IN_PROGRESS");
        JsonNode handedBack = api().post(path(other, "hand-back"), officerToken, Map.of("remarks", "Not the person in the record")).data();
        assertThat(handedBack.path("status").asString()).isEqualTo("PENDING");
        assertThat(handedBack.path("unassignedReason").asString()).isEqualTo("RETURNED_BY_OFFICER");

        assertThat(api().post(path(taskId("RET001"), "start"), rootToken, Map.of()).status()).isEqualTo(403);
    }

    @Test
    void refersAHouseholdThatIsNotInIdpoor() {
        Long taskId = taskId("RET020");
        post(taskId, "start");
        Map<String, Object> form = form(api().get(path(taskId, "visit"), officerToken).data());
        members(form).add(member("100000000099", "Kim Sreyneang", "F", "1995-02-02", "SPOUSE"));
        form.put("idpoorReferral", Map.of("reason", "  "));
        assertThat(api().put(path(taskId, "visit"), officerToken, form).code()).isEqualTo("VALIDATION_FAILED");
        form.put("idpoorReferral", Map.of("reason", "Lost the only income; two children at school"));
        assertThat(api().put(path(taskId, "visit"), officerToken, form).code()).isEqualTo("VISIT_SAVED");
        api().postFile(path(taskId, "visit/photo"), officerToken, "file", "visit.jpg", "image/jpeg", JPEG);
        assertThat(post(taskId, "complete").code()).isEqualTo("TASK_COMPLETED");
        drainJobs();

        assertThat(MINISTRIES.received()).hasSize(2);
        StubMinistries.Received idpoor = MINISTRIES.received().stream().filter(call -> call.path().contains("idpoor")).findFirst().orElseThrow();
        assertThat(idpoor.body()).contains("\"recordType\":\"HOUSEHOLD_REFERRAL\"", "Lost the only income; two children at school",
                "\"idpoorStanding\":\"NOT_REGISTERED\"", "Kim Sreyneang");
    }

    @Test
    void showsTheDashboardAndResetsPasswords() {
        JsonNode dashboard = api().get("/api/v1/dashboard", rootToken).data();
        assertThat(dashboard.path("returneesReceived").asInt()).isEqualTo(20);
        assertThat(dashboard.path("householdsReceived").asInt()).isEqualTo(15);
        assertThat(dashboard.path("returneesWithoutTicket").asInt()).isEqualTo(3);
        assertThat(dashboard.path("ticketsByStatus").path("PENDING").asInt()).isEqualTo(16);
        assertThat(api().get("/api/v1/dashboard", officerToken).status()).isEqualTo(403);
        assertThat(api().get("/api/v1/exchange-logs", officerToken).status()).isEqualTo(403);

        ApiClient.Response reset = api().put("/api/v1/users/" + officerId + "/password", rootToken, Map.of());
        assertThat(reset.code()).isEqualTo("PASSWORD_RESET");
        assertThat(reset.data().path("account").path("user").path("mustChangePassword").asBoolean()).isTrue();
        assertThat(api().get("/api/v1/tasks", officerToken).status()).isEqualTo(401);
        String temporaryToken = api().login(officerUsername, reset.data().path("temporaryPassword").asString());
        assertThat(api().get("/api/v1/tasks", temporaryToken).code()).isEqualTo("PASSWORD_CHANGE_REQUIRED");
    }

    private String photoFileName(Long taskId) {
        return jdbc.sql("SELECT i.file_name FROM task_visits v JOIN images i ON i.id = v.photo_image_id WHERE v.task_id = ?")
                .param(taskId).query(String.class).single();
    }

    private Long taskId(String recordId) {
        return jdbc.sql("""
                        SELECT t.id FROM tasks t JOIN task_returnees tr ON tr.task_id = t.id
                        JOIN mlvt_returnees r ON r.id = tr.mlvt_returnee_id WHERE r.record_id = :recordId
                        ORDER BY t.id DESC LIMIT 1
                        """).param("recordId", recordId).query(Long.class).single();
    }

    private List<String> actions(Long taskId) {
        return jdbc.sql("SELECT action FROM task_activities WHERE task_id = :taskId ORDER BY id").param("taskId", taskId).query(String.class).list();
    }

    private List<String> allowed(Long taskId, String token) {
        return api().get("/api/v1/tasks/" + taskId, token).data().path("allowedActions").valueStream().map(JsonNode::asString).toList();
    }

    private ApiClient.Response post(Long taskId, String action) {
        return api().post(path(taskId, action), officerToken, Map.of());
    }

    private static String path(Long taskId, String action) {
        return "/api/v1/tasks/" + taskId + "/" + action;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> form(JsonNode visit) {
        return jsonMapper.convertValue(visit.path("form"), LinkedHashMap.class);
    }

    @SuppressWarnings("unchecked")
    private static List<Object> members(Map<String, Object> form) {
        Map<String, Object> household = (Map<String, Object>) form.get("household");
        List<Object> members = new ArrayList<>((List<Object>) household.get("members"));
        household.put("members", members);
        return members;
    }

    private static Map<String, Object> member(String nationalId, String fullNameEn, String sex, String dateOfBirth, String relationship) {
        Map<String, Object> member = new LinkedHashMap<>();
        member.put("nationalId", nationalId);
        member.put("fullNameEn", fullNameEn);
        member.put("sex", sex);
        member.put("dateOfBirth", dateOfBirth);
        member.put("relationshipToHead", relationship);
        member.put("maritalStatus", "MARRIED");
        member.put("disability", "NONE");
        member.put("vitalStatus", "ALIVE");
        return member;
    }
}
