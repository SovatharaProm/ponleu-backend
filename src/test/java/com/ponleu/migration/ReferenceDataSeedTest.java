package com.ponleu.migration;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.support.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReferenceDataSeedTest extends IntegrationTest {

    private long count(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }

    @Test
    void seedsTheAdministrativeHierarchy() {
        assertThat(count("SELECT count(*) FROM provinces")).isEqualTo(25);
        assertThat(count("SELECT count(*) FROM districts")).isEqualTo(210);
        assertThat(count("SELECT count(*) FROM communes")).isEqualTo(1661);
        assertThat(count("SELECT count(*) FROM villages")).isEqualTo(14582);
    }

    @Test
    void keepsConflictingVillageRowsWithTheirValidationStatus() {
        assertThat(count("SELECT count(*) FROM villages WHERE validation_status = 'VALID'")).isEqualTo(14477);
        assertThat(count("SELECT count(*) FROM villages WHERE validation_status = 'MALFORMED_CODE'")).isEqualTo(9);
        assertThat(count("SELECT count(*) FROM villages WHERE validation_status = 'DUPLICATE_CODE'")).isEqualTo(71);
        assertThat(count("SELECT count(*) FROM villages WHERE validation_status = 'PARENT_MISMATCH'")).isEqualTo(25);
    }

    @Test
    void keepsVillageIdsStableAcrossSeeds() {
        assertThat(jdbc.sql("SELECT code || ' ' || name_en FROM villages WHERE id = 1").query(String.class).single())
                .isEqualTo("01020101 Ou Thum");
        assertThat(count("SELECT max(id) FROM villages")).isEqualTo(14582);
    }

    @Test
    void seedsTheTwoDataSources() {
        assertThat(jdbc.sql("SELECT string_agg(code, ',' ORDER BY id) FROM data_sources").query(String.class).single()).isEqualTo("MLVT,IDPOOR,MOSVY,MOI");
    }
}
