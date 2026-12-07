package com.ponleu.integration;

import com.ponleu.dataset.DatasetHouseholdStatusLookup;
import com.ponleu.dataset.DatasetReturneeDirectory;
import com.ponleu.dataset.DatasetReturneeFeed;
import com.ponleu.dataset.IdpoorHouseholdStatusRepository;
import com.ponleu.dataset.MlvtReturneeRepository;
import com.ponleu.source.SourceProperties;
import com.ponleu.verification.CamdxHouseholdStatusLookup;
import com.ponleu.verification.HouseholdStatusLookup;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SourceAdapterConfig {

    @Bean
    ReturneeFeed returneeFeed(SourceProperties sources, CamdxGateway gateway, CamdxProperties camdx, MlvtReturneeRepository returnees) {
        return switch (sources.mode()) {
            case CAMDX -> new CamdxReturneeFeed(gateway, camdx);
            case DATASET -> new DatasetReturneeFeed(returnees, camdx.pageSize());
        };
    }

    @Bean
    ReturneeDirectory returneeDirectory(SourceProperties sources, MlvtReturneeRepository returnees) {
        return switch (sources.mode()) {
            case CAMDX -> returneeIds -> Map.of();
            case DATASET -> new DatasetReturneeDirectory(returnees);
        };
    }

    @Bean
    HouseholdStatusLookup householdStatusLookup(SourceProperties sources, CamdxGateway gateway, CamdxProperties camdx,
                                                IdpoorHouseholdStatusRepository statuses) {
        return switch (sources.mode()) {
            case CAMDX -> new CamdxHouseholdStatusLookup(gateway, camdx);
            case DATASET -> new DatasetHouseholdStatusLookup(statuses);
        };
    }
}
