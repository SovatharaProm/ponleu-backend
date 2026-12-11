package com.ponleu.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.config.CamdxProperties;
import com.ponleu.config.StorageProperties;
import com.ponleu.enums.SourceCode;
import com.ponleu.scheduler.JobRunner;
import com.ponleu.security.PushSignatureVerifier;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class IntegrationTest {

    protected static final String ROOT_USERNAME = "root";
    protected static final String ROOT_PASSWORD = "root-test-password";
    protected static final String OFFICER_PASSWORD = "officer-password";
    protected static final Path MOCK_DATA = Path.of("..", "data", "mock");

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

    protected ApiClient.Response pushFile(SourceCode source, String mockFile) {
        try {
            return pushBytes(client(source), Files.readAllBytes(MOCK_DATA.resolve(mockFile)), clock.instant().getEpochSecond(), true);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    protected ApiClient.Response pushJson(SourceCode source, Object payload) {
        return pushBytes(client(source), jsonMapper.writeValueAsBytes(payload), clock.instant().getEpochSecond(), true);
    }

    protected ApiClient.Response pushBytes(CamdxProperties.Client client, byte[] body, long epochSeconds, boolean validSignature) {
        String timestamp = String.valueOf(epochSeconds);
        String signature = validSignature ? PushSignatureVerifier.signatureHeader(client.secret(), timestamp, body) : "sha256=" + "00".repeat(32);
        return api().postBytes("/api/v1/camdx/push", Map.of(PushSignatureVerifier.CLIENT_HEADER, client.clientId(),
                PushSignatureVerifier.TIMESTAMP_HEADER, timestamp, PushSignatureVerifier.SIGNATURE_HEADER, signature), body);
    }

    protected CamdxProperties.Client client(SourceCode source) {
        return camdx.clients().stream().filter(client -> client.source() == source).findFirst().orElseThrow();
    }

    protected void clearCaseData() {
        jdbc.sql("""
                TRUNCATE task_activities, task_visits, submissions, task_returnees, tasks, processing_jobs, person_documents, images,
                         mlvt_returnees, idpoor_household_members, idpoor_households, camdx_transactions, officer_communes, exchange_logs
                """).update();
    }
}
