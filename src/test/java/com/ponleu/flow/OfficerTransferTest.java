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

class OfficerTransferTest extends IntegrationTest {

    private String rootToken;
    private Long leavingId;
    private String leavingUsername;
    private Long replacementId;
    private String replacementUsername;

    @BeforeEach
    void setUp() {
        clearCaseData();
        rootToken = rootToken();
        leavingUsername = unique("leaving");
        leavingId = createOfficer(rootToken, leavingUsername, List.of("010201", "010202"));
        replacementUsername = unique("replacement");
        replacementId = createOfficer(rootToken, replacementUsername, List.of());
        ingestFile(SourceCode.IDPOOR, "idpoor/01-households.json");
        ingestFile(SourceCode.MLVT, "mlvt/01-returnees.json");
        drainJobs();
    }

    @Test
    void handsCommunesAndOpenTasksToTheReplacementAndDeactivatesTheLeavingOfficer() {
        String leavingToken = api().login(leavingUsername, OFFICER_PASSWORD);
        List<Long> open = openTasksOf(leavingId);
        assertThat(open).isNotEmpty();
        Long started = open.getFirst();
        api().post("/api/v1/tasks/" + started + "/start", leavingToken, Map.of());

        ApiClient.Response transfer = api().post("/api/v1/users/" + leavingId + "/transfer", rootToken, Map.of("toOfficerId", replacementId));

        assertThat(transfer.code()).isEqualTo("OFFICER_TRANSFERRED");
        assertThat(transfer.data().path("tasksTransferred").asInt()).isEqualTo(open.size());
        assertThat(transfer.data().path("communeCodes").valueStream().map(JsonNode::asString).toList()).containsExactly("010201", "010202");
        assertThat(openTasksOf(leavingId)).isEmpty();
        assertThat(openTasksOf(replacementId)).containsExactlyInAnyOrderElementsOf(open);
        assertThat(status(started)).isEqualTo("IN_PROGRESS");
        assertThat(api().get("/api/v1/users/" + leavingId, rootToken).data().path("active").asBoolean()).isFalse();
        assertThat(api().get("/api/v1/auth/me", leavingToken).status()).isEqualTo(401);

        String replacementToken = api().login(replacementUsername, OFFICER_PASSWORD);
        assertThat(api().get("/api/v1/auth/me", replacementToken).data().path("communes").toString()).contains("010201", "010202");
        assertThat(api().get("/api/v1/tasks/" + started, replacementToken).data().path("allowedActions").valueStream().map(JsonNode::asString).toList())
                .contains("HOLD", "EDIT_VISIT");
        assertThat(jdbc.sql("SELECT remarks FROM task_activities WHERE task_id = ? AND action = 'TRANSFERRED'").param(started).query(String.class).single())
                .startsWith("Handed over from Officer " + leavingUsername);
        JsonNode officers = api().get("/api/v1/commune-assignments?filter[districtCode]=0102", rootToken).data().get(0).path("officers");
        assertThat(officers.valueStream().map(officer -> officer.path("id").asLong()).toList()).containsExactly(replacementId);
    }

    @Test
    void refusesTheSameOfficerAndAnInactiveReplacement() {
        assertThat(api().post("/api/v1/users/" + leavingId + "/transfer", rootToken, Map.of("toOfficerId", leavingId)).code())
                .isEqualTo("TRANSFER_TO_SAME_OFFICER");
        api().patch("/api/v1/users/" + replacementId, rootToken, Map.of("active", false));
        assertThat(api().post("/api/v1/users/" + leavingId + "/transfer", rootToken, Map.of("toOfficerId", replacementId)).code())
                .isEqualTo("NOT_AN_OFFICER");
        assertThat(openTasksOf(leavingId)).isNotEmpty();
    }

    private List<Long> openTasksOf(Long officerId) {
        return jdbc.sql("SELECT id FROM tasks WHERE assigned_officer_id = ? AND status <> 'COMPLETED' ORDER BY id")
                .param(officerId).query(Long.class).list();
    }

    private String status(Long taskId) {
        return jdbc.sql("SELECT status FROM tasks WHERE id = ?").param(taskId).query(String.class).single();
    }
}
