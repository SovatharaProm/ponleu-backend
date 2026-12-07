package com.ponleu.migration;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.support.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReferenceDataMigrationTest extends IntegrationTest {

    private long count(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }

    @Test
    void loadsTheAdministrativeHierarchy() {
        assertThat(count("SELECT count(*) FROM provinces")).isEqualTo(25);
        assertThat(count("SELECT count(*) FROM districts")).isEqualTo(210);
        assertThat(count("SELECT count(*) FROM communes")).isEqualTo(1661);
        assertThat(count("SELECT count(*) FROM villages")).isEqualTo(14582);
    }

    @Test
    void quarantinesConflictingVillageRowsWithoutRepairingThem() {
        assertThat(count("SELECT count(*) FROM villages WHERE validation_status = 'VALID'")).isEqualTo(14477);
        assertThat(count("SELECT count(*) FROM villages WHERE validation_status = 'MALFORMED_CODE'")).isEqualTo(9);
        assertThat(count("SELECT count(*) FROM villages WHERE validation_status = 'DUPLICATE_CODE'")).isEqualTo(71);
        assertThat(count("SELECT count(*) FROM villages WHERE validation_status = 'PARENT_MISMATCH'")).isEqualTo(25);
        assertThat(count("""
                SELECT count(*) FROM reference_data_issues i
                JOIN reference_datasets d USING (dataset_id)
                WHERE d.dataset_code = 'GEOGRAPHICAL_LIST_2025' AND i.field_name = 'village_code'
                """)).isEqualTo(105);
    }

    @Test
    void resolvesEveryProvincialStatisticToAnOfficialCode() {
        assertThat(count("SELECT count(DISTINCT province_code) FROM population_estimates")).isEqualTo(25);
        assertThat(count("SELECT count(*) FROM population_distribution WHERE geo_level = 'PROVINCE'")).isEqualTo(25);
        assertThat(count("SELECT sum(households) FROM population_distribution WHERE geo_level = 'PROVINCE'")).isEqualTo(3737911);
        assertThat(count("SELECT sum(population_total) FROM population_distribution WHERE geo_level = 'PROVINCE'")).isEqualTo(17280543);
    }

    @Test
    void keepsImplausibleSourceValuesAndFlagsThem() {
        assertThat(count("SELECT pregnant_women FROM population_estimates WHERE province_code = '12'")).isEqualTo(36);
        List<String> flagged = jdbc.sql("""
                SELECT p.province_code || ':' || i.field_name
                FROM reference_data_issues i
                JOIN population_estimates p ON p.dataset_id = i.dataset_id AND p.source_row = i.source_row
                WHERE i.issue_code = 'IMPLAUSIBLE_VALUE'
                ORDER BY 1
                """).query(String.class).list();
        assertThat(flagged).containsExactly("06:age_1_4_years", "12:pregnant_women");
    }

    @Test
    void loadsNationalStatistics() {
        assertThat(count("SELECT count(*) FROM employment_by_sector")).isEqualTo(5);
        assertThat(count("SELECT count(*) FROM employment_status_by_age")).isEqualTo(6);
        assertThat(count("SELECT count(*) FROM net_migration")).isEqualTo(66);
        assertThat(count("SELECT net_migration FROM net_migration WHERE year = 2024")).isEqualTo(-32960);
        assertThat(count("SELECT count(*) FROM migrant_job_search_methods")).isEqualTo(30);
    }

    @Test
    void seedsExchangePartnersWithOneCheckpointPerStream() {
        List<String> checkpoints = jdbc.sql("""
                SELECT s.source_code || '/' || c.service_name
                FROM sync_checkpoints c
                JOIN data_sources s USING (source_id)
                ORDER BY 1
                """).query(String.class).list();
        assertThat(checkpoints).containsExactly("IDPOOR/assessment-status", "MLVT/returnees");
    }
}
