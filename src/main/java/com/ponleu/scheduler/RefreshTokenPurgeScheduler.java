package com.ponleu.scheduler;

import com.ponleu.service.SessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RefreshTokenPurgeScheduler {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenPurgeScheduler.class);

    private final SessionService sessions;

    public RefreshTokenPurgeScheduler(SessionService sessions) {
        this.sessions = sessions;
    }

    @Scheduled(initialDelayString = "PT10M", fixedDelayString = "${ponleu.security.refresh-token-purge-interval}")
    public void purge() {
        int purged = sessions.purgeExpiredRefreshTokens();
        if (purged > 0) {
            log.info("Purged {} expired refresh tokens", purged);
        }
    }
}
