package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.service.CamdxOutboundClient;
import com.ponleu.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = {
        "ponleu.camdx.outbound.base-url=",
        "ponleu.camdx.outbound.client-id=",
        "ponleu.camdx.outbound.api-key="
})
class SendingTurnedOffTest extends IntegrationTest {

    @Autowired
    private CamdxOutboundClient outbound;

    @Test
    void startsWithoutAMinistryAddressAndKeepsSendingOff() {
        assertThat(outbound.enabled()).isFalse();
        assertThat(api().get("/actuator/health", null).status()).isEqualTo(200);
        assertThat(api().get("/api/v1/sync-runs/status", rootToken()).status()).isEqualTo(200);
    }
}
