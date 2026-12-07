package com.ponleu.support;

import com.ponleu.integration.PushSignatureVerifier;
import com.ponleu.job.JobRunner;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class IntegrationTest {

    protected static final CamdxStub CAMDX = CamdxStub.start();
    protected static final String ROOT_USERNAME = "root";
    protected static final String ROOT_PASSWORD = "root-test-password";

    @DynamicPropertySource
    static void camdxProperties(DynamicPropertyRegistry registry) {
        registry.add("ponleu.camdx.base-url", CAMDX::baseUrl);
    }

    @LocalServerPort
    private int port;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected JsonMapper jsonMapper;

    @Autowired
    protected JobRunner jobRunner;

    @Autowired
    protected PushSignatureVerifier signatures;

    @Autowired
    protected Clock clock;

    protected ApiClient api() {
        return new ApiClient("http://127.0.0.1:" + port, jsonMapper);
    }

    protected String rootToken() {
        return api().login(ROOT_USERNAME, ROOT_PASSWORD);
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
        ApiClient.Response created = api().post("/api/v1/admin/users", adminToken,
                Map.of("username", username, "fullName", "Officer " + username, "password", "officer-password", "role", "OFFICER"));
        Long officerId = Long.valueOf(created.data().path("id").asString());
        if (!communeCodes.isEmpty()) {
            api().post("/api/v1/admin/users/" + officerId + "/communes", adminToken, Map.of("communeCodes", communeCodes));
        }
        return officerId;
    }

    protected Map<String, Object> returnee(String returneeId, String personId, String communeCode, String employment, OffsetDateTime updatedAt) {
        return Map.of(
                "returneeId", returneeId,
                "personId", personId,
                "returnDate", updatedAt.toLocalDate().minusDays(5).toString(),
                "employmentStatus", employment,
                "communeCode", communeCode,
                "updatedAt", updatedAt.toString());
    }

    protected String firstValidVillageCode(String communeCode) {
        return jdbc.sql("SELECT village_code FROM villages WHERE commune_code = :commune AND validation_status = 'VALID' ORDER BY village_code LIMIT 1")
                .param("commune", communeCode)
                .query(String.class)
                .single();
    }

    protected long villageCount(String communeCode) {
        return jdbc.sql("SELECT count(*) FROM villages WHERE commune_code = :commune")
                .param("commune", communeCode)
                .query(Long.class)
                .single();
    }

    protected static Map<String, Object> inVillage(Map<String, Object> record, String villageCode) {
        Map<String, Object> located = new HashMap<>(record);
        located.put("villageCode", villageCode);
        return located;
    }

    protected ApiClient.Response push(String sourceCode, String transactionId, List<Map<String, Object>> records) {
        return pushRaw(sourceCode, Map.of(
                "transactionId", transactionId,
                "service", "mlvt.returnees",
                "sentAt", OffsetDateTime.now(clock).toString(),
                "records", records), clock.instant().getEpochSecond(), true);
    }

    protected ApiClient.Response pushRaw(String sourceCode, Map<String, Object> payload, long epochSeconds, boolean validSignature) {
        byte[] body = jsonMapper.writeValueAsBytes(payload);
        String timestamp = String.valueOf(epochSeconds);
        String signature = validSignature ? signatures.signatureHeader(timestamp, body) : "sha256=" + "00".repeat(32);
        return api().postBytes("/api/v1/camdx/push/" + sourceCode,
                Map.of(PushSignatureVerifier.TIMESTAMP_HEADER, timestamp, PushSignatureVerifier.SIGNATURE_HEADER, signature), body);
    }

    protected static String matchedHousehold(String personId, String householdId, String registration, String equityCard,
                                             String assessment, String assessmentReference, String lastAssessmentDate, String communeCode) {
        return """
                {"personId":"%s","identityMatchStatus":"MATCHED","householdId":"%s","registrationStatus":"%s",
                 "equityCardStatus":"%s","assessmentStatus":"%s","assessmentReference":%s,"lastAssessmentDate":%s,
                 "communeCode":"%s","updatedAt":"2026-11-30T09:00:00+07:00"}
                """.formatted(personId, householdId, registration, equityCard, assessment,
                assessmentReference == null ? "null" : "\"" + assessmentReference + "\"",
                lastAssessmentDate == null ? "null" : "\"" + lastAssessmentDate + "\"",
                communeCode);
    }

    protected Long eventId(String returneeId) {
        return jdbc.sql("SELECT event_id FROM vulnerability_events WHERE source_reference = :reference")
                .param("reference", returneeId)
                .query(Long.class)
                .single();
    }

    protected String eventStatus(String returneeId) {
        return jdbc.sql("SELECT processing_status FROM vulnerability_events WHERE source_reference = :reference")
                .param("reference", returneeId)
                .query(String.class)
                .single();
    }
}
