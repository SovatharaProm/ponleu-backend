package com.ponleu.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.config.CamdxProperties;
import com.ponleu.config.StorageProperties;
import com.ponleu.dto.request.IdpoorRecord;
import com.ponleu.dto.request.MlvtRecord;
import com.ponleu.dto.response.FieldViolation;
import com.ponleu.dto.response.RejectedRecord;
import com.ponleu.enums.SourceCode;
import com.ponleu.model.IntakeResult;
import com.ponleu.scheduler.JobRunner;
import com.ponleu.service.RecordIntakeService;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class IntegrationTest {

    protected static final String ROOT_USERNAME = "root";
    protected static final String ROOT_PASSWORD = "root-test-password";
    protected static final String OFFICER_PASSWORD = "officer-password";
    protected static final Path FIXTURES = Path.of("src", "test", "resources", "fixtures");

    @LocalServerPort
    private int port;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected JsonMapper jsonMapper;

    @Autowired
    protected JobRunner jobRunner;

    @Autowired
    protected CamdxProperties camdx;

    @Autowired
    private RecordIntakeService intake;

    @Autowired
    protected Clock clock;

    @Autowired
    private StorageProperties storage;

    protected ApiClient api() {
        return new ApiClient("http://127.0.0.1:" + port, jsonMapper);
    }

    protected String rootToken() {
        return api().login(ROOT_USERNAME, ROOT_PASSWORD);
    }

    protected Path imageFile(String fileName) {
        return Path.of(storage.path(), "images", fileName);
    }

    protected static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    protected int drainJobs() {
        int total = 0;
        for (int round = 0; round < 200; round++) {
            int ran = jobRunner.runDueJobs();
            if (ran == 0) {
                return total;
            }
            total += ran;
        }
        throw new IllegalStateException("Job queue did not drain");
    }

    protected Long createOfficer(String adminToken, String username, List<String> communeCodes) {
        ApiClient.Response created = api().post("/api/v1/users", adminToken, Map.of("username", username, "fullName", "Officer " + username,
                "email", username + "@ponleu.test", "role", "OFFICER", "communeCodes", communeCodes));
        assertThat(created.status()).as("create officer %s", username).isEqualTo(201);
        String temporaryToken = api().login(username, created.data().path("temporaryPassword").asString());
        ApiClient.Response changed = api().post("/api/v1/auth/password", temporaryToken,
                Map.of("currentPassword", created.data().path("temporaryPassword").asString(), "newPassword", OFFICER_PASSWORD));
        assertThat(changed.code()).isEqualTo("PASSWORD_CHANGED");
        return created.data().path("account").path("user").path("id").asLong();
    }

    protected String createAdmin(String rootToken, String username) {
        ApiClient.Response created = api().post("/api/v1/users", rootToken, Map.of("username", username, "fullName", "Admin " + username,
                "email", username + "@ponleu.test", "role", "ADMIN"));
        assertThat(created.status()).as("create admin %s", username).isEqualTo(201);
        String temporaryPassword = created.data().path("temporaryPassword").asString();
        String temporaryToken = api().login(username, temporaryPassword);
        assertThat(api().post("/api/v1/auth/password", temporaryToken, Map.of("currentPassword", temporaryPassword, "newPassword", OFFICER_PASSWORD))
                .code()).isEqualTo("PASSWORD_CHANGED");
        return api().login(username, OFFICER_PASSWORD);
    }

    protected ApiClient.Response ingestFile(SourceCode source, String mockFile) {
        try {
            return ingest(source, jsonMapper.readTree(Files.readAllBytes(FIXTURES.resolve(mockFile))));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    protected ApiClient.Response ingestJson(SourceCode source, Object payload) {
        return ingest(source, jsonMapper.valueToTree(payload));
    }

    private ApiClient.Response ingest(SourceCode source, JsonNode payload) {
        String transactionId = payload.path("transactionId").asString();
        JsonNode nodes = payload.path("records");
        List<RejectedRecord> rejected = new ArrayList<>();
        List<Integer> positions = new ArrayList<>();
        List<MlvtRecord> returnees = new ArrayList<>();
        List<IdpoorRecord> households = new ArrayList<>();
        for (int index = 0; index < nodes.size(); index++) {
            JsonNode node = nodes.get(index);
            try {
                if (source == SourceCode.MLVT) {
                    returnees.add(jsonMapper.treeToValue(node, MlvtRecord.class));
                } else {
                    households.add(jsonMapper.treeToValue(node, IdpoorRecord.class));
                }
                positions.add(index);
            } catch (JacksonException exception) {
                String field = exception.getPath().stream()
                        .map(reference -> reference.getPropertyName() == null ? String.valueOf(reference.getIndex()) : reference.getPropertyName())
                        .reduce((parent, child) -> parent + "." + child)
                        .orElse("record");
                JsonNode id = node.get(source == SourceCode.MLVT ? "recordId" : "householdId");
                rejected.add(new RejectedRecord(index, id == null ? null : id.asString(), List.of(new FieldViolation(field, "has an invalid value"))));
            }
        }
        IntakeResult result = source == SourceCode.MLVT ? intake.returnees(source, transactionId, returnees)
                : intake.households(source, transactionId, households);
        result.rejected().forEach(record -> rejected.add(new RejectedRecord(positions.get(record.index()), record.reference(), record.errors())));
        rejected.sort(Comparator.comparingInt(RejectedRecord::index));
        ObjectNode body = jsonMapper.createObjectNode();
        body.put("code", result.alreadyProcessed() ? "TRANSACTION_ALREADY_PROCESSED" : "INTAKE_ACCEPTED");
        body.set("data", jsonMapper.valueToTree(Map.of("transactionId", transactionId, "received", nodes.size(), "accepted", result.accepted(),
                "duplicates", result.duplicates(), "rejected", rejected)));
        return new ApiClient.Response(result.alreadyProcessed() ? 200 : 202, body);
    }

    protected void clearCaseData() {
        jdbc.sql("""
                TRUNCATE shock_events, task_activities, task_visits, submissions, task_returnees, tasks, processing_jobs, images,
                         mlvt_returnees, idpoor_household_members, idpoor_households, camdx_transactions, officer_communes, exchange_logs
                """).update();
    }
}
