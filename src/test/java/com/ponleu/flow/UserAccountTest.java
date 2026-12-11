package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.enums.SourceCode;
import com.ponleu.support.ApiClient;
import com.ponleu.support.IntegrationTest;
import com.ponleu.support.RecordingPasswordResetMailer;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;

class UserAccountTest extends IntegrationTest {

    @Autowired
    private RecordingPasswordResetMailer mailer;

    private String rootToken;

    @BeforeEach
    void setUp() {
        clearCaseData();
        rootToken = rootToken();
    }

    @Test
    void createsAnOfficerWithCommunesAndATemporaryPasswordThatMustBeChanged() {
        String username = unique("new");
        ApiClient.Response created = api().post("/api/v1/users", rootToken, Map.of("username", username, "fullName", "New Officer",
                "email", username.toUpperCase() + "@Ponleu.TEST", "role", "OFFICER", "communeCodes", List.of("010201", "010202")));

        assertThat(created.status()).isEqualTo(201);
        String temporaryPassword = created.data().path("temporaryPassword").asString();
        assertThat(temporaryPassword).hasSize(12);
        JsonNode account = created.data().path("account");
        assertThat(account.path("user").path("email").asString()).isEqualTo(username + "@ponleu.test");
        assertThat(account.path("user").path("mustChangePassword").asBoolean()).isTrue();
        assertThat(account.path("permissions").valueStream().map(JsonNode::asString).toList()).contains("TASK_WORK");
        assertThat(account.path("communes").size()).isEqualTo(2);

        JsonNode login = api().tokens(username, temporaryPassword);
        assertThat(login.path("profile").path("user").path("mustChangePassword").asBoolean()).isTrue();
        String temporaryToken = login.path("access_token").asString();
        assertThat(api().get("/api/v1/tasks", temporaryToken).code()).isEqualTo("PASSWORD_CHANGE_REQUIRED");
        assertThat(api().get("/api/v1/auth/me", temporaryToken).status()).isEqualTo(200);

        assertThat(changePassword(temporaryToken, "not-the-password", "officer-own-password").code()).isEqualTo("CURRENT_PASSWORD_INCORRECT");
        assertThat(changePassword(temporaryToken, temporaryPassword, temporaryPassword).code()).isEqualTo("PASSWORD_UNCHANGED");
        ApiClient.Response changed = changePassword(temporaryToken, temporaryPassword, "officer-own-password");

        assertThat(changed.code()).isEqualTo("PASSWORD_CHANGED");
        assertThat(changed.data().path("profile").path("user").path("mustChangePassword").asBoolean()).isFalse();
        assertThat(api().get("/api/v1/tasks", changed.data().path("access_token").asString()).status()).isEqualTo(200);
        assertThat(api().get("/api/v1/auth/me", temporaryToken).status()).isEqualTo(401);
        assertThat(api().login(username, "officer-own-password")).isNotBlank();
    }

    @Test
    void rejectsATakenEmailAndCommunesForNonOfficers() {
        String first = unique("first");
        createOfficer(rootToken, first, List.of());

        ApiClient.Response duplicate = api().post("/api/v1/users", rootToken, Map.of("username", unique("second"), "fullName", "Second",
                "email", first.toUpperCase() + "@ponleu.test", "role", "OFFICER"));
        ApiClient.Response adminWithCommunes = api().post("/api/v1/users", rootToken, Map.of("username", unique("admin"), "fullName", "Admin",
                "email", unique("admin") + "@ponleu.test", "role", "ADMIN", "communeCodes", List.of("010201")));

        assertThat(duplicate.code()).isEqualTo("EMAIL_TAKEN");
        assertThat(adminWithCommunes.code()).isEqualTo("NOT_AN_OFFICER");
    }

    @Test
    void editsDetailsAndCommunesAndSuspendsAndUnsuspends() {
        String username = unique("edit");
        Long officerId = createOfficer(rootToken, username, List.of("010201"));

        ApiClient.Response edited = api().patch("/api/v1/users/" + officerId, rootToken, Map.of("fullName", "Renamed Officer",
                "email", username + "@new.ponleu.test", "communeCodes", List.of("010202", "010203")));

        assertThat(edited.code()).isEqualTo("USER_UPDATED");
        assertThat(edited.data().path("user").path("fullName").asString()).isEqualTo("Renamed Officer");
        assertThat(edited.data().path("user").path("email").asString()).isEqualTo(username + "@new.ponleu.test");
        assertThat(edited.data().path("communes").valueStream().map(commune -> commune.path("commune").path("code").asString()).toList())
                .containsExactlyInAnyOrder("010202", "010203");

        assertThat(api().patch("/api/v1/users/" + officerId, rootToken, Map.of("active", false)).data().path("user").path("active").asBoolean())
                .isFalse();
        assertThat(api().post("/api/v1/auth/login", null, Map.of("username", username, "password", OFFICER_PASSWORD)).code())
                .isEqualTo("INVALID_CREDENTIALS");
        assertThat(api().patch("/api/v1/users/" + officerId, rootToken, Map.of("active", true)).data().path("user").path("active").asBoolean())
                .isTrue();
        assertThat(api().login(username, OFFICER_PASSWORD)).isNotBlank();
        assertThat(api().patch("/api/v1/users/" + officerId, rootToken, Map.of()).code()).isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void onlyTheSuperAdminChangesRolesAndOnlyForOfficersWithoutOpenTasks() {
        String adminUsername = unique("admin");
        String adminToken = activatedAccount(adminUsername, "ADMIN");
        String busyUsername = unique("busy");
        Long busyId = createOfficer(rootToken, busyUsername, List.of("010201"));
        Long freeId = createOfficer(rootToken, unique("free"), List.of("010203"));
        pushFile(SourceCode.IDPOOR, "idpoor/01-households.json");
        pushFile(SourceCode.MLVT, "mlvt/01-returnees.json");
        drainJobs();

        assertThat(permissions(rootToken)).contains("ROLE_ASSIGN");
        assertThat(permissions(adminToken)).doesNotContain("ROLE_ASSIGN");
        assertThat(api().patch("/api/v1/users/" + freeId, adminToken, Map.of("role", "ADMIN")).code()).isEqualTo("ROLE_NOT_ALLOWED");
        assertThat(api().patch("/api/v1/users/" + freeId, rootToken, Map.of("role", "SUPER_ADMIN")).code()).isEqualTo("ROLE_NOT_ALLOWED");
        assertThat(api().patch("/api/v1/users/" + busyId, rootToken, Map.of("role", "ADMIN")).code()).isEqualTo("OFFICER_HAS_OPEN_TASKS");

        ApiClient.Response promoted = api().patch("/api/v1/users/" + freeId, rootToken, Map.of("role", "ADMIN"));

        assertThat(promoted.data().path("user").path("role").asString()).isEqualTo("ADMIN");
        assertThat(promoted.data().path("permissions").valueStream().map(JsonNode::asString).toList()).contains("TASK_VIEW_ALL")
                .doesNotContain("TASK_WORK");
        assertThat(promoted.data().path("communes").size()).isZero();
        JsonNode coverage = api().get("/api/v1/commune-assignments?filter[districtCode]=0102&per_page=100", rootToken).data();
        assertThat(coverage.valueStream().flatMap(commune -> commune.path("officers").valueStream()).map(officer -> officer.path("id").asLong()).toList())
                .contains(busyId).doesNotContain(freeId);
        assertThat(api().patch("/api/v1/users/" + busyId, adminToken, Map.of("communeCodes", List.of("010202"))).code())
                .isEqualTo("USER_UPDATED");
    }

    @Test
    void sendsAResetLinkThatSetsANewPasswordOnce() {
        String username = unique("forgot");
        createOfficer(rootToken, username, List.of());
        String email = username + "@ponleu.test";

        assertThat(api().post("/api/v1/auth/forgot-password", null, Map.of("email", "nobody-" + email)).status()).isEqualTo(202);
        assertThat(mailer.countTo("nobody-" + email)).isZero();
        assertThat(api().post("/api/v1/auth/forgot-password", null, Map.of("email", email.toUpperCase())).code())
                .isEqualTo("PASSWORD_RESET_REQUESTED");

        URI link = mailer.lastLinkTo(email).orElseThrow();
        assertThat(link.toString()).startsWith("http://localhost:3000/reset-password?token=");
        String token = UriComponentsBuilder.fromUri(link).build().getQueryParams().getFirst("token");
        String oldToken = api().login(username, OFFICER_PASSWORD);

        assertThat(api().post("/api/v1/auth/reset-password", null, Map.of("token", token, "newPassword", "reset-own-password")).code())
                .isEqualTo("PASSWORD_RESET");
        assertThat(api().post("/api/v1/auth/reset-password", null, Map.of("token", token, "newPassword", "another-password")).code())
                .isEqualTo("INVALID_RESET_TOKEN");
        assertThat(api().get("/api/v1/auth/me", oldToken).status()).isEqualTo(401);
        assertThat(api().login(username, "reset-own-password")).isNotBlank();
    }

    @Test
    void listsRolesWithTheirPermissions() {
        JsonNode roles = api().get("/api/v1/roles", rootToken).data();

        assertThat(roles.valueStream().map(role -> role.path("role").asString()).toList()).containsExactly("SUPER_ADMIN", "ADMIN", "OFFICER");
        assertThat(roles.get(0).path("assignable").asBoolean()).isFalse();
        assertThat(roles.get(1).path("assignable").asBoolean()).isTrue();
        assertThat(roles.get(2).path("permissions").valueStream().map(JsonNode::asString).toList())
                .containsExactly("TASK_VIEW", "TASK_WORK", "PERSON_DATA_VIEW");
        String officer = unique("roles");
        createOfficer(rootToken, officer, List.of());
        assertThat(api().get("/api/v1/roles", api().login(officer, OFFICER_PASSWORD)).status()).isEqualTo(403);
    }

    private ApiClient.Response changePassword(String token, String currentPassword, String newPassword) {
        return api().post("/api/v1/auth/password", token, Map.of("currentPassword", currentPassword, "newPassword", newPassword));
    }

    private String activatedAccount(String username, String role) {
        ApiClient.Response created = api().post("/api/v1/users", rootToken, Map.of("username", username, "fullName", "Account " + username,
                "email", username + "@ponleu.test", "role", role));
        String temporaryPassword = created.data().path("temporaryPassword").asString();
        return changePassword(api().login(username, temporaryPassword), temporaryPassword, "account-own-password")
                .data().path("access_token").asString();
    }

    private List<String> permissions(String token) {
        return api().get("/api/v1/auth/me", token).data().path("permissions").valueStream().map(JsonNode::asString).toList();
    }
}
