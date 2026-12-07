package com.ponleu.identity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RefreshTokenPurge {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenPurge.class);

    private final SessionService sessions;

    public RefreshTokenPurge(SessionService sessions) {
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
