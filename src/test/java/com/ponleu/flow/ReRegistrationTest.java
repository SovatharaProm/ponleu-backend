package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.enums.SourceCode;
import com.ponleu.support.IntegrationTest;
import java.io.IOException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

class ReRegistrationTest extends IntegrationTest {

    private String officerToken;

    @BeforeEach
    void setUp() {
        clearCaseData();
        String officer = unique("rereg");
        createOfficer(rootToken(), officer, List.of("010201"));
        officerToken = api().login(officer, OFFICER_PASSWORD);
        ingestFile(SourceCode.IDPOOR, "idpoor/01-households.json");
        drainJobs();
    }

    @Test
    void linksTheSamePersonUnderANewRecordAndOpensAFollowUpOnlyForANewReturn() throws IOException {
        push(record("RET020"));
        Long first = taskOf("RET020");
        assertThat(type(first)).isEqualTo("INITIAL_ASSESSMENT");

        push(record("RET020").put("recordId", "RET020-B"));
        assertThat(taskOf("RET020-B")).isEqualTo(first);
        assertThat(tasksOfPerson("RET020")).isEqualTo(1);
        assertThat(activities(first)).contains("MLVT record RET020-B has the same national ID as a record on this task; linked, no second task");

        close(first);
        push(record("RET020").put("recordId", "RET020-C"));
        assertThat(taskOf("RET020-C")).isEqualTo(first);
        assertThat(tasksOfPerson("RET020")).isEqualTo(1);
        assertThat(activities(first)).contains("MLVT record RET020-C has the same national ID and return as a record on this task; linked, no new visit");

        ObjectNode returnedAgain = record("RET020").put("recordId", "RET020-D")
                .put("returnDate", LocalDate.now(clock).minusDays(1).toString())
                .put("updatedAt", OffsetDateTime.now(clock).toString());
        push(returnedAgain);
        Long followUp = taskOf("RET020-D");
        assertThat(followUp).isNotEqualTo(first);
        assertThat(tasksOfPerson("RET020")).isEqualTo(2);
        assertThat(jdbc.sql("SELECT previous_task_id FROM tasks WHERE id = ?").param(followUp).query(Long.class).single()).isEqualTo(first);
        assertThat(jdbc.sql("SELECT status FROM tasks WHERE id = ?").param(followUp).query(String.class).single()).isEqualTo("PENDING");
    }

    @Test
    void linksAReRegisteredHouseholdMemberToTheVisitAlreadyDone() throws IOException {
        push(record("RET019"));
        Long first = taskOf("RET019");
        assertThat(type(first)).isEqualTo("REASSESSMENT");

        close(first);
        push(record("RET019").put("recordId", "RET019-B"));
        assertThat(taskOf("RET019-B")).isEqualTo(first);
        assertThat(tasksOfPerson("RET019")).isEqualTo(1);
    }

    private ObjectNode record(String recordId) throws IOException {
        JsonNode file = jsonMapper.readTree(MOCK_DATA.resolve("mlvt/01-returnees.json").toFile());
        return (ObjectNode) file.path("records").valueStream()
                .filter(node -> node.path("recordId").asString().equals(recordId))
                .findFirst().orElseThrow().deepCopy();
    }

    private void push(ObjectNode record) {
        assertThat(ingestJson(SourceCode.MLVT, Map.of("transactionId", unique("TX"), "sentAt", OffsetDateTime.now(clock).toString(),
                "records", List.of(record))).status()).isEqualTo(202);
        drainJobs();
    }

    private void close(Long taskId) {
        assertThat(api().post("/api/v1/tasks/" + taskId + "/close", officerToken, Map.of("outcome", "NOT_FOUND", "remarks", "Not at home"))
                .data().path("status").asString()).isEqualTo("COMPLETED");
    }

    private Long taskOf(String recordId) {
        return jdbc.sql("""
                SELECT t.id FROM tasks t JOIN task_returnees tr ON tr.task_id = t.id
                JOIN mlvt_returnees r ON r.id = tr.mlvt_returnee_id WHERE r.record_id = ?
                ORDER BY t.id DESC LIMIT 1
                """).param(recordId).query(Long.class).single();
    }

    private long tasksOfPerson(String recordId) {
        return jdbc.sql("""
                SELECT count(DISTINCT tr.task_id) FROM task_returnees tr JOIN mlvt_returnees r ON r.id = tr.mlvt_returnee_id
                WHERE r.national_id_hash = (SELECT national_id_hash FROM mlvt_returnees WHERE record_id = ?)
                """).param(recordId).query(Long.class).single();
    }

    private String type(Long taskId) {
        return jdbc.sql("SELECT task_type FROM tasks WHERE id = ?").param(taskId).query(String.class).single();
    }

    private List<String> activities(Long taskId) {
        return jdbc.sql("SELECT remarks FROM task_activities WHERE task_id = ? AND remarks IS NOT NULL").param(taskId).query(String.class).list();
    }
}
