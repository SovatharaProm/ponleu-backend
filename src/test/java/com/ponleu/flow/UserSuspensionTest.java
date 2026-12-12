package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.enums.SourceCode;
import com.ponleu.support.ApiClient;
import com.ponleu.support.IntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class UserSuspensionTest extends IntegrationTest {

    private String rootToken;

    @BeforeEach
    void setUp() {
        clearCaseData();
        rootToken = rootToken();
    }

    @Test
    void suspendingAnOfficerHandsTheirTasksToAnotherOfficerAndBlocksSignIn() {
        String leaving = unique("suspend-a");
        Long leavingId = createOfficer(rootToken, leaving, List.of("010201"));
        Long stayingId = createOfficer(rootToken, unique("suspend-b"), List.of("010201"));
        loadCases();
        List<Long> leavingTasks = openTasksOf(leavingId);
        assertThat(leavingTasks).isNotEmpty();
        String leavingToken = api().login(leaving, OFFICER_PASSWORD);
        assertThat(api().post("/api/v1/tasks/" + leavingTasks.getFirst() + "/start", leavingToken, null).status()).isEqualTo(200);

        ApiClient.Response suspended = api().post("/api/v1/users/" + leavingId + "/suspend", rootToken, Map.of("reason", "On leave until January"));
        assertThat(suspended.status()).isEqualTo(200);
        assertThat(suspended.code()).isEqualTo("USER_SUSPENDED");
        assertThat(suspended.data().path("tasksReassigned").asInt()).isEqualTo(leavingTasks.size());
        assertThat(suspended.data().path("tasksWaiting").asInt()).isZero();
        JsonNode user = suspended.data().path("user").path("user");
        assertThat(user.path("active").asBoolean()).isFalse();
        assertThat(user.path("suspensionReason").asString()).isEqualTo("On leave until January");
        assertThat(user.path("suspendedAt").isNull()).isFalse();

        assertThat(openTasksOf(leavingId)).isEmpty();
        assertThat(openTasksOf(stayingId)).containsAll(leavingTasks);
        assertThat(status(leavingTasks.getFirst())).isEqualTo("PENDING");

        assertThat(api().get("/api/v1/tasks", leavingToken).status()).isEqualTo(401);
        ApiClient.Response login = api().post("/api/v1/auth/login", null, Map.of("username", leaving, "password", OFFICER_PASSWORD));
        assertThat(login.status()).isEqualTo(403);
        assertThat(login.code()).isEqualTo("ACCOUNT_SUSPENDED");
        ApiClient.Response wrongPassword = api().post("/api/v1/auth/login", null, Map.of("username", leaving, "password", "not-the-password"));
        assertThat(wrongPassword.code()).isEqualTo("INVALID_CREDENTIALS");

        assertThat(api().post("/api/v1/users/" + leavingId + "/suspend", rootToken, null).code()).isEqualTo("USER_ALREADY_SUSPENDED");
        assertThat(api().post("/api/v1/users/" + leavingId + "/communes", rootToken, Map.of("communeCodes", List.of("010202"))).code())
                .isEqualTo("NOT_AN_OFFICER");
        assertThat(api().put("/api/v1/tasks/" + leavingTasks.getFirst() + "/assignee", rootToken, Map.of("officerId", leavingId)).code())
                .isEqualTo("NOT_AN_OFFICER");

        ApiClient.Response restored = api().post("/api/v1/users/" + leavingId + "/unsuspend", rootToken, null);
        assertThat(restored.code()).isEqualTo("USER_UNSUSPENDED");
        assertThat(restored.data().path("tasksPickedUp").asInt()).isZero();
        assertThat(restored.data().path("user").path("user").path("active").asBoolean()).isTrue();
        assertThat(restored.data().path("user").path("user").path("suspensionReason").isNull()).isTrue();
        assertThat(api().login(leaving, OFFICER_PASSWORD)).isNotBlank();
        assertThat(api().post("/api/v1/users/" + leavingId + "/unsuspend", rootToken, null).code()).isEqualTo("USER_NOT_SUSPENDED");
    }

    @Test
    void suspendingTheOnlyOfficerOfACommuneParksTheTasksUntilTheyReturn() {
        Long onlyId = createOfficer(rootToken, unique("suspend-only"), List.of("010202"));
        loadCases();
        List<Long> tasks = openTasksOf(onlyId);
        assertThat(tasks).isNotEmpty();

        ApiClient.Response suspended = api().patch("/api/v1/users/" + onlyId, rootToken, Map.of("active", false));
        assertThat(suspended.status()).isEqualTo(200);
        assertThat(count("SELECT count(*) FROM tasks WHERE commune_code = '010202' AND status <> 'COMPLETED' AND assigned_officer_id IS NULL "
                + "AND unassigned_reason = 'NO_OFFICER_FOR_COMMUNE'")).isEqualTo(tasks.size());

        ApiClient.Response restored = api().post("/api/v1/users/" + onlyId + "/unsuspend", rootToken, null);
        assertThat(restored.data().path("tasksPickedUp").asInt()).isEqualTo(tasks.size());
        assertThat(openTasksOf(onlyId)).containsExactlyInAnyOrderElementsOf(tasks);
    }

    @Test
    void onlyHigherRolesCanSuspendAndNobodySuspendsThemselves() {
        Long rootId = jdbc.sql("SELECT id FROM users WHERE username = :username").param("username", ROOT_USERNAME).query(Long.class).single();
        assertThat(api().post("/api/v1/users/" + rootId + "/suspend", rootToken, null).code()).isEqualTo("ROLE_NOT_ALLOWED");

        String admin = unique("suspend-admin");
        String adminToken = createAdmin(rootToken, admin);
        Long adminId = jdbc.sql("SELECT id FROM users WHERE username = :username").param("username", admin).query(Long.class).single();
        String otherAdmin = unique("suspend-admin2");
        createAdmin(rootToken, otherAdmin);
        Long otherAdminId = jdbc.sql("SELECT id FROM users WHERE username = :username").param("username", otherAdmin).query(Long.class).single();
        assertThat(api().post("/api/v1/users/" + otherAdminId + "/suspend", adminToken, null).code()).isEqualTo("ROLE_NOT_ALLOWED");
        assertThat(api().post("/api/v1/users/" + rootId + "/suspend", adminToken, null).code()).isEqualTo("ROLE_NOT_ALLOWED");

        String officer = unique("suspend-officer");
        Long officerId = createOfficer(rootToken, officer, List.of("120101"));
        assertThat(api().post("/api/v1/users/" + officerId + "/suspend", adminToken, null).code()).isEqualTo("USER_SUSPENDED");
        assertThat(api().post("/api/v1/users/" + officerId + "/unsuspend", adminToken, null).code()).isEqualTo("USER_UNSUSPENDED");
        assertThat(api().post("/api/v1/users/" + adminId + "/suspend", api().login(officer, OFFICER_PASSWORD), null).status()).isEqualTo(403);

        assertThat(api().post("/api/v1/users/" + adminId + "/suspend", rootToken, Map.of("reason", "Left the project")).code()).isEqualTo("USER_SUSPENDED");
        assertThat(api().get("/api/v1/users", adminToken).status()).isEqualTo(401);
    }

    @Test
    void removingACommuneKeepsWhoCompletedTheWorkThere() {
        String officer = unique("history");
        Long officerId = createOfficer(rootToken, officer, List.of("010202", "120101"));
        loadCases();
        Long taskId = openTasksOf(officerId).getFirst();
        String officerToken = api().login(officer, OFFICER_PASSWORD);
        assertThat(api().post("/api/v1/tasks/" + taskId + "/close", officerToken,
                Map.of("outcome", "NOT_FOUND", "remarks", "Nobody at the address after three visits")).status()).isEqualTo(200);

        assertThat(api().delete("/api/v1/users/" + officerId + "/communes/010202", rootToken).status()).isEqualTo(200);
        assertThat(jdbc.sql("SELECT assigned_officer_id FROM tasks WHERE id = :id").param("id", taskId).query(Long.class).single())
                .isEqualTo(officerId);
        assertThat(communesOf(officerId)).containsExactly("120101");
        assertThat(count("SELECT count(*) FROM officer_communes WHERE commune_code = '010202' AND revoked_at IS NOT NULL")).isEqualTo(1);
        assertThat(api().delete("/api/v1/users/" + officerId + "/communes/010202", rootToken).code()).isEqualTo("COMMUNE_NOT_FOUND");

        assertThat(api().post("/api/v1/users/" + officerId + "/communes", rootToken, Map.of("communeCodes", List.of("010202"))).status())
                .isEqualTo(200);
        assertThat(communesOf(officerId)).containsExactlyInAnyOrder("010202", "120101");
        assertThat(count("SELECT count(*) FROM officer_communes WHERE commune_code = '010202' AND revoked_at IS NULL")).isEqualTo(1);
    }

    @Test
    void changingRolesRespectsOpenTasksAndClearsCommunes() {
        Long busyId = createOfficer(rootToken, unique("role-busy"), List.of("010202"));
        loadCases();
        assertThat(openTasksOf(busyId)).isNotEmpty();
        assertThat(api().patch("/api/v1/users/" + busyId, rootToken, Map.of("role", "ADMIN")).code()).isEqualTo("OFFICER_HAS_OPEN_TASKS");

        Long freeId = createOfficer(rootToken, unique("role-free"), List.of("120802"));
        ApiClient.Response promoted = api().patch("/api/v1/users/" + freeId, rootToken, Map.of("role", "ADMIN"));
        assertThat(promoted.status()).isEqualTo(200);
        assertThat(promoted.data().path("user").path("role").asString()).isEqualTo("ADMIN");
        assertThat(promoted.data().path("communes").size()).isZero();
        assertThat(count("SELECT count(*) FROM officer_communes WHERE officer_id = " + freeId + " AND revoked_at IS NULL")).isZero();
        JsonNode overview = api().get("/api/v1/commune-assignments?filter[districtCode]=1208", rootToken).data();
        assertThat(overview.valueStream().filter(row -> row.path("commune").path("code").asString().equals("120802")).findFirst().orElseThrow()
                .path("officers").size()).isZero();

        ApiClient.Response demoted = api().patch("/api/v1/users/" + freeId, rootToken, Map.of("role", "OFFICER", "communeCodes", List.of("120802")));
        assertThat(demoted.status()).isEqualTo(200);
        assertThat(communesOf(freeId)).containsExactly("120802");

        String admin = unique("role-admin");
        String adminToken = createAdmin(rootToken, admin);
        assertThat(api().patch("/api/v1/users/" + freeId, adminToken, Map.of("role", "ADMIN")).code()).isEqualTo("ROLE_NOT_ALLOWED");
    }

    private void loadCases() {
        ingestFile(SourceCode.IDPOOR, "idpoor/01-households.json");
        ingestFile(SourceCode.MLVT, "mlvt/01-returnees.json");
        drainJobs();
    }

    private List<Long> openTasksOf(Long officerId) {
        return jdbc.sql("SELECT id FROM tasks WHERE assigned_officer_id = :officerId AND status <> 'COMPLETED' ORDER BY id")
                .param("officerId", officerId).query(Long.class).list();
    }

    private List<String> communesOf(Long officerId) {
        JsonNode communes = api().get("/api/v1/users/" + officerId, rootToken).data().path("communes");
        return communes.valueStream().map(location -> location.path("commune").path("code").asString()).toList();
    }

    private String status(Long taskId) {
        return jdbc.sql("SELECT status FROM tasks WHERE id = :id").param("id", taskId).query(String.class).single();
    }

    private long count(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
