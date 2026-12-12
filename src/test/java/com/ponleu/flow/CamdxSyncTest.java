package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.support.ApiClient;
import com.ponleu.support.IntegrationTest;
import com.ponleu.support.StubCamdx;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

class CamdxSyncTest extends IntegrationTest {

    private static final StubCamdx CAMDX = StubCamdx.start("/camdx/dataset.json");

    private record SyncedTask(String type, String priority, String matchResult, String communeCode, String officer, String status) {
    }

    @DynamicPropertySource
    static void camdx(DynamicPropertyRegistry registry) {
        registry.add("ponleu.camdx.inbound.base-url", CAMDX::baseUrl);
        registry.add("ponleu.camdx.inbound.secret", () -> StubCamdx.SECRET);
    }

    @AfterAll
    static void stop() {
        CAMDX.stop();
    }

    @BeforeEach
    void setUp() {
        clearCaseData();
        CAMDX.clearRequests();
    }

    @Test
    void turnsCamdxJobLossEventsIntoAssignedTasks() {
        String rootToken = rootToken();
        String senSokOfficer = unique("officer-1208");
        createOfficer(rootToken, senSokOfficer, List.of("120801", "120802"));
        createOfficer(rootToken, unique("officer-1206"), List.of("120608", "120609", "120610", "120611", "120612"));

        ApiClient.Response started = api().post("/api/v1/sync-runs", rootToken, null);
        assertThat(started.status()).isEqualTo(202);
        assertThat(started.code()).isEqualTo("SYNC_STARTED");
        assertThat(started.data().path("status").asString()).isEqualTo("RUNNING");
        JsonNode result = awaitRun(rootToken, started.data().path("id").asLong());
        assertThat(result.path("status").asString()).isEqualTo("SUCCEEDED");
        assertThat(result.path("trigger").asString()).isEqualTo("MANUAL");
        assertThat(result.path("areasChecked").asInt()).isEqualTo(14);
        assertThat(result.path("eventsFound").asInt()).isEqualTo(3);
        assertThat(result.path("eventsNew").asInt()).isEqualTo(3);
        assertThat(result.path("recordsRejected").asInt()).isZero();
        assertThat(CAMDX.requests()).noneMatch(path -> path.contains("/mlvt/"));
        drainJobs();

        SyncedTask jobLossTuekThla = task("SHOCK-EVENT-0010");
        assertThat(jobLossTuekThla.type()).isEqualTo("REASSESSMENT");
        assertThat(jobLossTuekThla.priority()).isEqualTo("MEDIUM");
        assertThat(jobLossTuekThla.matchResult()).isEqualTo("MATCHED");
        assertThat(jobLossTuekThla.communeCode()).isEqualTo("120802");
        assertThat(jobLossTuekThla.officer()).startsWith("officer-1208");
        assertThat(jobLossTuekThla.status()).isEqualTo("PENDING");

        SyncedTask jobLossSplitCommune = task("SHOCK-EVENT-0005");
        assertThat(jobLossSplitCommune.type()).isEqualTo("INITIAL_ASSESSMENT");
        assertThat(jobLossSplitCommune.priority()).isEqualTo("HIGH");
        assertThat(jobLossSplitCommune.matchResult()).isEqualTo("NO_IDPOOR_DATA");
        assertThat(jobLossSplitCommune.communeCode()).isEqualTo("120608");
        assertThat(jobLossSplitCommune.officer()).startsWith("officer-1206");

        assertThat(count("SELECT count(*) FROM tasks t JOIN mlvt_returnees r ON r.id = t.representative_returnee_id "
                + "WHERE r.record_id = 'SHOCK-EVENT-0018'")).isZero();
        assertThat(count("SELECT count(*) FROM tasks")).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM shock_events")).isEqualTo(3);
        assertThat(count("SELECT count(*) FROM shock_events WHERE event_type <> 'JOB_LOSS'")).isZero();
        assertThat(count("SELECT count(*) FROM shock_events WHERE commune_match = 'SPLIT'")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM mlvt_returnees WHERE return_from = 'KH' AND return_reason = 'JOB_LOSS'")).isEqualTo(3);
        assertThat(count("SELECT count(*) FROM mlvt_returnees WHERE phone_encrypted IS NOT NULL")).isZero();

        ApiClient.Response again = api().post("/api/v1/sync-runs", rootToken, null);
        JsonNode second = awaitRun(rootToken, again.data().path("id").asLong());
        assertThat(second.path("eventsFound").asInt()).isEqualTo(3);
        assertThat(second.path("eventsNew").asInt()).isZero();
        drainJobs();
        assertThat(count("SELECT count(*) FROM tasks")).isEqualTo(2);

        JsonNode runs = api().get("/api/v1/sync-runs?sort=-startedAt", rootToken).data();
        assertThat(runs.size()).isEqualTo(2);
        JsonNode status = api().get("/api/v1/sync-runs/status", rootToken).data();
        assertThat(status.path("running").asBoolean()).isFalse();
        assertThat(status.path("currentRun").isNull()).isTrue();
        assertThat(status.path("lastRun").path("id").asLong()).isEqualTo(second.path("id").asLong());
        assertThat(status.path("eventTypes").get(0).asString()).isEqualTo("JOB_LOSS");
        assertThat(status.path("eventTypes").size()).isEqualTo(1);
        assertThat(status.path("scheduleEnabled").asBoolean()).isFalse();

        JsonNode stats = api().get("/api/v1/dashboard/me", api().login(senSokOfficer, OFFICER_PASSWORD)).data();
        assertThat(stats.path("openTasks").asLong()).isEqualTo(1);
        assertThat(stats.path("tasksByStatus").path("PENDING").asLong()).isEqualTo(1);
        assertThat(stats.path("completedTotal").asLong()).isZero();
        assertThat(api().get("/api/v1/dashboard/me", rootToken).status()).isEqualTo(403);
    }

    @Test
    void onlyAdminsCanRunTheSync() {
        String rootToken = rootToken();
        String officer = unique("officer-sync");
        createOfficer(rootToken, officer, List.of("120802"));
        String officerToken = api().login(officer, OFFICER_PASSWORD);
        assertThat(api().post("/api/v1/sync-runs", officerToken, null).status()).isEqualTo(403);
        assertThat(api().get("/api/v1/sync-runs/status", officerToken).status()).isEqualTo(403);
        String admin = unique("admin-sync");
        String adminToken = createAdmin(rootToken, admin);
        assertThat(api().get("/api/v1/sync-runs/status", adminToken).status()).isEqualTo(200);
    }

    private JsonNode awaitRun(String token, long runId) {
        for (int attempt = 0; attempt < 300; attempt++) {
            JsonNode run = api().get("/api/v1/sync-runs/" + runId, token).data();
            if (!"RUNNING".equals(run.path("status").asString())) {
                return run;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(exception);
            }
        }
        throw new IllegalStateException("Sync run " + runId + " did not finish");
    }

    private SyncedTask task(String recordId) {
        return jdbc.sql("""
                        SELECT t.task_type, t.priority, t.match_result, t.commune_code, u.username, t.status
                        FROM tasks t
                        JOIN mlvt_returnees r ON r.id = t.representative_returnee_id
                        LEFT JOIN users u ON u.id = t.assigned_officer_id
                        WHERE r.record_id = :recordId
                        """)
                .param("recordId", recordId)
                .query((row, index) -> new SyncedTask(row.getString(1), row.getString(2), row.getString(3), row.getString(4), row.getString(5),
                        row.getString(6)))
                .single();
    }

    private long count(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
