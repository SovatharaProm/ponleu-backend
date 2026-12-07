package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.support.ApiClient;
import com.ponleu.support.IntegrationTest;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class AuthorizationFlowTest extends IntegrationTest {

    private static final String SEN_SOK = "1208";
    private static final String PHNOM_PENH_THMEI = "120801";
    private static final String TUEK_THLA = "120802";
    private static final String BANTEAY_NEANG = "010201";

    private Long referralIn(String communeCode, Long villageId) {
        return jdbc.sql("""
                INSERT INTO referrals (household_reference, commune_code, village_id, referral_type, priority, reason, recommended_action, rule_id, rule_version)
                VALUES (:household, :commune, :village, 'INITIAL_ASSESSMENT', 'HIGH', 'Test referral', 'Visit household', 'SP001', 1)
                RETURNING referral_id
                """)
                .param("household", unique("HH"))
                .param("commune", communeCode)
                .param("village", villageId)
                .query(Long.class)
                .single();
    }

    private Long referralIn(String communeCode) {
        return jdbc.sql("""
                INSERT INTO referrals (household_reference, commune_code, referral_type, priority, reason, recommended_action, rule_id, rule_version)
                VALUES (:household, :commune, 'INITIAL_ASSESSMENT', 'HIGH', 'Test referral', 'Visit household', 'SP001', 1)
                RETURNING referral_id
                """)
                .param("household", unique("HH"))
                .param("commune", communeCode)
                .query(Long.class)
                .single();
    }

    private static List<String> values(JsonNode array, String field) {
        return StreamSupport.stream(array.spliterator(), false).map(node -> node.path(field).asString()).toList();
    }

    private static List<String> strings(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false).map(JsonNode::asString).toList();
    }

    @Test
    void cascadingGeographyListsKhanSenSokAndItsSangkats() {
        String token = rootToken();
        assertThat(values(api().get("/api/v1/geography/provinces", token).data(), "code")).hasSize(25).contains("12");
        assertThat(values(api().get("/api/v1/geography/provinces/12/districts", token).data(), "code")).contains(SEN_SOK);
        assertThat(values(api().get("/api/v1/geography/districts/" + SEN_SOK + "/communes", token).data(), "code"))
                .contains(PHNOM_PENH_THMEI, TUEK_THLA);
        assertThat(api().get("/api/v1/geography/districts/9999/communes", token).code()).isEqualTo("DISTRICT_NOT_FOUND");
    }

    @Test
    void everyEndpointLivesUnderApiV1() {
        String token = rootToken();
        assertThat(api().get("/geography/provinces", token).status()).isEqualTo(404);
        assertThat(api().get("/api/v1/geography/provinces", token).status()).isEqualTo(200);
    }

    @Test
    void officersOnlySeeReferralsInTheCommunesAnAdminAssignedThem() {
        String root = rootToken();
        String adminUsername = unique("admin");
        ApiClient.Response admin = api().post("/api/v1/admin/users", root,
                Map.of("username", adminUsername, "fullName", "Commune Admin", "password", "admin-password", "role", "ADMIN"));
        assertThat(admin.status()).isEqualTo(201);
        String adminToken = api().login(adminUsername, "admin-password");

        String officerUsername = unique("officer");
        Long officerId = createOfficer(adminToken, officerUsername, List.of(PHNOM_PENH_THMEI, TUEK_THLA));
        ApiClient.Response profile = api().get("/api/v1/admin/users/" + officerId, adminToken);
        assertThat((long) profile.data().path("villages").size()).isEqualTo(villageCount(PHNOM_PENH_THMEI) + villageCount(TUEK_THLA));
        assertThat(profile.data().path("villages").get(0).path("district").path("code").asString()).isEqualTo(SEN_SOK);

        ApiClient.Response overview = api().get("/api/v1/admin/village-assignments?communeCode=" + PHNOM_PENH_THMEI, adminToken);
        assertThat((long) overview.data().size()).isEqualTo(villageCount(PHNOM_PENH_THMEI));
        StreamSupport.stream(overview.data().spliterator(), false)
                .forEach(village -> assertThat(values(village.path("officers"), "username")).contains(officerUsername));

        Long inSenSok = referralIn(PHNOM_PENH_THMEI);
        Long elsewhere = referralIn(BANTEAY_NEANG);
        String officerToken = api().login(officerUsername, "officer-password");

        ApiClient.Response inbox = api().get("/api/v1/referrals?size=100", officerToken);
        assertThat(inbox.status()).isEqualTo(200);
        List<String> visibleIds = values(inbox.data().path("items"), "id");
        assertThat(visibleIds).contains(inSenSok.toString()).doesNotContain(elsewhere.toString());
        StreamSupport.stream(inbox.data().path("items").spliterator(), false)
                .forEach(item -> assertThat(item.path("location").path("commune").path("code").asString()).isIn(PHNOM_PENH_THMEI, TUEK_THLA));

        assertThat(api().get("/api/v1/referrals/" + inSenSok, officerToken).status()).isEqualTo(200);
        assertThat(api().get("/api/v1/referrals/" + elsewhere, officerToken).code()).isEqualTo("REFERRAL_NOT_FOUND");
        assertThat(api().get("/api/v1/referrals?communeCode=" + BANTEAY_NEANG, officerToken).code()).isEqualTo("LOCATION_OUT_OF_SCOPE");
        assertThat(api().get("/api/v1/admin/users", officerToken).status()).isEqualTo(403);
        assertThat(api().get("/api/v1/admin/jobs", officerToken).code()).isEqualTo("FORBIDDEN");
        assertThat(api().post("/api/v1/admin/sources/MLVT/sync", officerToken, Map.of()).code()).isEqualTo("FORBIDDEN");
        assertThat(strings(api().get("/api/v1/auth/me", officerToken).data().path("permissions"))).containsExactly("REFERRAL_VIEW", "PERSON_DATA_VIEW");

        assertThat(api().put("/api/v1/admin/users/" + officerId + "/villages?communeCode=" + PHNOM_PENH_THMEI, adminToken,
                Map.of("villageIds", List.of())).status()).isEqualTo(200);
        assertThat(api().get("/api/v1/referrals/" + inSenSok, officerToken).code()).isEqualTo("REFERRAL_NOT_FOUND");

        assertThat(api().patch("/api/v1/admin/users/" + officerId + "/status", adminToken, Map.of("active", false)).status()).isEqualTo(200);
        assertThat(api().get("/api/v1/auth/me", officerToken).status()).isEqualTo(401);
    }

    @Test
    void anOfficerHoldingOneVillageSeesItsReferralsAndTheCommuneFallbackButNotOtherVillages() {
        String root = rootToken();
        String officerUsername = unique("officer");
        Long officerId = createOfficer(root, officerUsername, List.of());
        List<Long> villages = jdbc.sql("SELECT village_id FROM villages WHERE commune_code = :commune AND validation_status = 'VALID' ORDER BY village_code LIMIT 2")
                .param("commune", TUEK_THLA)
                .query(Long.class)
                .list();
        assertThat(api().post("/api/v1/admin/users/" + officerId + "/villages", root, Map.of("villageIds", List.of(villages.get(0)))).status())
                .isEqualTo(200);
        Long mine = referralIn(TUEK_THLA, villages.get(0));
        Long neighbour = referralIn(TUEK_THLA, villages.get(1));
        Long communeOnly = referralIn(TUEK_THLA);
        String officerToken = api().login(officerUsername, "officer-password");

        List<String> visible = values(api().get("/api/v1/referrals?size=100", officerToken).data().path("items"), "id");

        assertThat(visible).contains(mine.toString(), communeOnly.toString()).doesNotContain(neighbour.toString());
        assertThat(api().get("/api/v1/referrals/" + neighbour, officerToken).code()).isEqualTo("REFERRAL_NOT_FOUND");
        assertThat(values(api().get("/api/v1/geography/communes/" + TUEK_THLA + "/villages", officerToken).data(), "id"))
                .contains(villages.get(0).toString(), villages.get(1).toString());
        ApiClient.Response foreignVillage = api().put("/api/v1/admin/users/" + officerId + "/villages?communeCode=" + PHNOM_PENH_THMEI, root,
                Map.of("villageIds", List.of(villages.get(1))));
        assertThat(foreignVillage.code()).isEqualTo("VILLAGE_OUTSIDE_COMMUNE");
        assertThat(api().patch("/api/v1/admin/users/" + officerId + "/status", root, Map.of("active", false)).status()).isEqualTo(200);
    }

    @Test
    void adminsCannotCreateAdminsAndOnlyOfficersReceiveCommunes() {
        String root = rootToken();
        String adminUsername = unique("admin");
        Long adminId = Long.valueOf(api().post("/api/v1/admin/users", root,
                Map.of("username", adminUsername, "fullName", "Admin", "password", "admin-password", "role", "ADMIN")).data().path("id").asString());
        String adminToken = api().login(adminUsername, "admin-password");

        ApiClient.Response promote = api().post("/api/v1/admin/users", adminToken,
                Map.of("username", unique("admin"), "fullName", "Another Admin", "password", "admin-password", "role", "ADMIN"));
        assertThat(promote.code()).isEqualTo("ROLE_NOT_ALLOWED");

        ApiClient.Response assignToAdmin = api().post("/api/v1/admin/users/" + adminId + "/communes", root,
                Map.of("communeCodes", List.of(TUEK_THLA)));
        assertThat(assignToAdmin.code()).isEqualTo("NOT_AN_OFFICER");

        ApiClient.Response unknownCommune = api().post("/api/v1/admin/users/" + createOfficer(root, unique("officer"), List.of()) + "/communes", root,
                Map.of("communeCodes", List.of("999999")));
        assertThat(unknownCommune.code()).isEqualTo("COMMUNE_NOT_FOUND");
    }

    @Test
    void requestsWithoutAValidTokenAreRejected() {
        assertThat(api().get("/api/v1/referrals", null).code()).isEqualTo("UNAUTHENTICATED");
        assertThat(api().get("/api/v1/referrals", "not-a-token").status()).isEqualTo(401);
        ApiClient.Response wrongPassword = api().post("/api/v1/auth/login", null, Map.of("username", ROOT_USERNAME, "password", "wrong-password"));
        assertThat(wrongPassword.code()).isEqualTo("INVALID_CREDENTIALS");
    }
}
