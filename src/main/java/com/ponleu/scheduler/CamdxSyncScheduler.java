package com.ponleu.scheduler;

import com.ponleu.config.CamdxProperties;
import com.ponleu.exception.ApiException;
import com.ponleu.service.CamdxSyncService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class CamdxSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(CamdxSyncScheduler.class);

    private final CamdxSyncService sync;
    private final boolean enabled;

    public CamdxSyncScheduler(CamdxSyncService sync, CamdxProperties properties) {
        this.sync = sync;
        this.enabled = properties.inbound().syncEnabled();
    }

    @Scheduled(initialDelayString = "PT20S", fixedDelayString = "${ponleu.camdx.inbound.sync-interval}")
    public void sync() {
        if (!enabled) {
            return;
        }
        try {
            sync.runScheduled();
        } catch (ApiException exception) {
            log.info("Skipped a scheduled CamDX sync: {}", exception.getMessage());
        }
    }
}
