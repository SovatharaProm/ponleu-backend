package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.service.SessionService;
import com.ponleu.support.ApiClient;
import com.ponleu.support.IntegrationTest;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class TokenLifecycleTest extends IntegrationTest {

    private static final String PASSWORD = "officer-password";
    private static final String SESSIONS_OF_USER = """
            SELECT s.id FROM auth_sessions s JOIN users u ON u.id = s.user_id WHERE u.username = :username
            """;

    @Autowired
    private SessionService sessions;

    private record Tokens(String access, String refresh) {

        static Tokens of(JsonNode data) {
            return new Tokens(data.path("access_token").asString(), data.path("refresh_token").asString());
        }
    }

    private String officer() {
        String username = unique("officer");
        officerWithoutSessions(rootToken(), username);
        return username;
    }

    private Long officerWithoutSessions(String adminToken, String username) {
        Long officerId = createOfficer(adminToken, username, List.of());
        jdbc.sql("DELETE FROM refresh_tokens WHERE auth_session_id IN (" + SESSIONS_OF_USER + ")").param("username", username).update();
        jdbc.sql("DELETE FROM auth_sessions WHERE id IN (" + SESSIONS_OF_USER + ")").param("username", username).update();
        return officerId;
    }

    private static List<String> texts(JsonNode array) {
        return array.valueStream().map(JsonNode::asString).toList();
    }

    private Tokens login(String username) {
        return Tokens.of(api().tokens(username, PASSWORD));
    }

    private ApiClient.Response refresh(String refreshToken) {
        return api().post("/api/v1/auth/refresh", null, Map.of("refresh_token", refreshToken));
    }

    private int me(String accessToken) {
        return api().get("/api/v1/auth/me", accessToken).status();
    }

    private String sessionState(String username) {
        return jdbc.sql("SELECT COALESCE(revoke_reason, 'ACTIVE') FROM auth_sessions WHERE id IN (" + SESSIONS_OF_USER + ")")
                .param("username", username)
                .query(String.class)
                .single();
    }

    private void shiftLoginBack(String username, String interval) {
        jdbc.sql("UPDATE auth_sessions SET created_at = created_at - CAST(:shift AS interval) WHERE id IN (" + SESSIONS_OF_USER + ")")
                .param("shift", interval)
                .param("username", username)
                .update();
    }

    @Test
    void loginReturnsABearerAccessTokenForOneHourAndARefreshTokenForTwelveHours() {
        JsonNode data = api().tokens(officer(), PASSWORD);

        assertThat(data.path("token_type").asString()).isEqualTo("Bearer");
        assertThat(data.path("expires_in").asLong()).isEqualTo(Duration.ofHours(1).toSeconds());
        assertThat(data.path("refresh_token_expires_in").asLong()).isEqualTo(Duration.ofHours(12).toSeconds());
        assertThat(data.path("refresh_token").asString()).hasSize(43);
        assertThat(me(data.path("access_token").asString())).isEqualTo(200);
        assertThat(data.path("profile").path("user").path("role").asString()).isEqualTo("OFFICER");
        assertThat(texts(data.path("profile").path("permissions"))).containsExactly("TASK_VIEW", "TASK_WORK", "PERSON_DATA_VIEW");
        assertThat(data.path("profile")).isEqualTo(api().get("/api/v1/auth/me", data.path("access_token").asString()).data());
        assertThat(jdbc.sql("SELECT count(*) FROM refresh_tokens WHERE token_hash = :raw")
                .param("raw", data.path("refresh_token").asString())
                .query(Long.class)
                .single()).isZero();
    }

    @Test
    void refreshRotatesTheRefreshTokenAndIssuesANewAccessToken() {
        String username = officer();
        Tokens first = login(username);

        ApiClient.Response response = refresh(first.refresh());

        assertThat(response.code()).isEqualTo("TOKEN_REFRESHED");
        Tokens second = Tokens.of(response.data());
        assertThat(second.refresh()).isNotEqualTo(first.refresh());
        assertThat(response.data().path("profile").path("user").path("username").asString()).isEqualTo(username);
        assertThat(me(second.access())).isEqualTo(200);
        assertThat(refresh(second.refresh()).status()).isEqualTo(200);
        assertThat(sessionState(username)).isEqualTo("ACTIVE");
    }

    @Test
    void refreshingNeverMovesTheSessionEndPastTwelveHoursAfterLogin() {
        String username = officer();
        Tokens tokens = login(username);
        shiftLoginBack(username, "11 hours 30 minutes");

        JsonNode data = refresh(tokens.refresh()).data();

        long thirtyMinutes = Duration.ofMinutes(30).toSeconds();
        assertThat(data.path("refresh_token_expires_in").asLong()).isBetween(thirtyMinutes - 60, thirtyMinutes);
        assertThat(data.path("expires_in").asLong()).isEqualTo(data.path("refresh_token_expires_in").asLong());
        assertThat(me(data.path("access_token").asString())).isEqualTo(200);
        assertThat(jdbc.sql("""
                SELECT count(*) FROM refresh_tokens t JOIN auth_sessions s ON s.id = t.auth_session_id
                WHERE t.used_at IS NULL AND t.expires_at = s.created_at + interval '12 hours' AND s.id IN (""" + SESSIONS_OF_USER + ")")
                .param("username", username)
                .query(Long.class)
                .single()).isEqualTo(1);
    }

    @Test
    void aSessionOlderThanTwelveHoursCannotBeRefreshed() {
        String username = officer();
        Tokens tokens = login(username);
        shiftLoginBack(username, "12 hours 1 minute");

        assertThat(refresh(tokens.refresh()).code()).isEqualTo("INVALID_REFRESH_TOKEN");
    }

    @Test
    void refreshIgnoresAStaleAccessTokenInTheAuthorizationHeader() {
        Tokens tokens = login(officer());

        ApiClient.Response response = api().post("/api/v1/auth/refresh", "expired-or-garbage", Map.of("refresh_token", tokens.refresh()));

        assertThat(response.code()).isEqualTo("TOKEN_REFRESHED");
    }

    @Test
    void parallelRefreshesWithinTheGracePeriodKeepTheSession() {
        String username = officer();
        Tokens first = login(username);

        ApiClient.Response tabOne = refresh(first.refresh());
        ApiClient.Response tabTwo = refresh(first.refresh());

        assertThat(tabOne.status()).isEqualTo(200);
        assertThat(tabTwo.status()).isEqualTo(200);
        assertThat(refresh(Tokens.of(tabOne.data()).refresh()).status()).isEqualTo(200);
        assertThat(refresh(Tokens.of(tabTwo.data()).refresh()).status()).isEqualTo(200);
        assertThat(sessionState(username)).isEqualTo("ACTIVE");
    }

    @Test
    void replayingARotatedRefreshTokenAfterTheGracePeriodRevokesTheWholeSession() {
        String username = officer();
        Tokens stolen = login(username);
        Tokens current = Tokens.of(refresh(stolen.refresh()).data());
        jdbc.sql("""
                UPDATE refresh_tokens SET issued_at = issued_at - interval '1 hour', used_at = used_at - interval '1 hour'
                WHERE used_at IS NOT NULL AND auth_session_id IN (""" + SESSIONS_OF_USER + ")")
                .param("username", username)
                .update();

        ApiClient.Response replay = refresh(stolen.refresh());

        assertThat(replay.code()).isEqualTo("INVALID_REFRESH_TOKEN");
        assertThat(sessionState(username)).isEqualTo("REFRESH_TOKEN_REUSED");
        assertThat(me(current.access())).isEqualTo(401);
        assertThat(refresh(current.refresh()).code()).isEqualTo("INVALID_REFRESH_TOKEN");
        assertThat(jdbc.sql("""
                SELECT count(*) FROM access_audit_logs a JOIN users u ON u.id = a.user_id
                WHERE u.username = :username AND a.action = 'REFRESH' AND a.outcome = 'DENIED'
                """)
                .param("username", username)
                .query(Long.class)
                .single()).isEqualTo(1);
    }

    @Test
    void expiredRefreshTokensAreRejectedAndPurged() {
        String username = officer();
        Tokens tokens = login(username);
        jdbc.sql("UPDATE refresh_tokens SET issued_at = now() - interval '8 days', expires_at = now() - interval '1 day' WHERE auth_session_id IN ("
                        + SESSIONS_OF_USER + ")")
                .param("username", username)
                .update();

        assertThat(refresh(tokens.refresh()).code()).isEqualTo("INVALID_REFRESH_TOKEN");
        assertThat(sessions.purgeExpiredRefreshTokens()).isPositive();
        assertThat(jdbc.sql("SELECT count(*) FROM refresh_tokens WHERE auth_session_id IN (" + SESSIONS_OF_USER + ")")
                .param("username", username)
                .query(Long.class)
                .single()).isZero();
    }

    @Test
    void logoutRevokesTheSessionSoBothTokensStopWorking() {
        String username = officer();
        Tokens tokens = login(username);

        ApiClient.Response logout = api().post("/api/v1/auth/logout", tokens.access(), Map.of("refresh_token", tokens.refresh()));

        assertThat(logout.code()).isEqualTo("LOGGED_OUT");
        assertThat(sessionState(username)).isEqualTo("LOGOUT");
        assertThat(me(tokens.access())).isEqualTo(401);
        assertThat(refresh(tokens.refresh()).code()).isEqualTo("INVALID_REFRESH_TOKEN");
        assertThat(api().post("/api/v1/auth/logout", null, Map.of("refresh_token", tokens.refresh())).code()).isEqualTo("LOGGED_OUT");
    }

    @Test
    void deactivatingAUserRevokesTheirSessionsForGood() {
        String root = rootToken();
        String username = unique("officer");
        Long officerId = officerWithoutSessions(root, username);
        Tokens tokens = login(username);

        assertThat(api().patch("/api/v1/users/" + officerId, root, Map.of("active", false)).status()).isEqualTo(200);
        assertThat(sessionState(username)).isEqualTo("USER_DEACTIVATED");
        assertThat(refresh(tokens.refresh()).code()).isEqualTo("INVALID_REFRESH_TOKEN");

        assertThat(api().patch("/api/v1/users/" + officerId, root, Map.of("active", true)).status()).isEqualTo(200);
        assertThat(refresh(tokens.refresh()).code()).isEqualTo("INVALID_REFRESH_TOKEN");
        assertThat(me(tokens.access())).isEqualTo(401);
    }

    @Test
    void missingOrMalformedRefreshTokensAreRejected() {
        assertThat(api().post("/api/v1/auth/refresh", null, Map.of()).code()).isEqualTo("INVALID_REFRESH_TOKEN");
        assertThat(refresh("").code()).isEqualTo("INVALID_REFRESH_TOKEN");
        assertThat(refresh("x".repeat(500)).code()).isEqualTo("INVALID_REFRESH_TOKEN");
        assertThat(refresh(UUID.randomUUID().toString()).code()).isEqualTo("INVALID_REFRESH_TOKEN");
    }
}
