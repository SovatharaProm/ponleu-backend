package com.ponleu.integration;

import com.ponleu.ingestion.IngestionResult;
import com.ponleu.shared.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/camdx/push")
public class CamdxPushController {

    private final CamdxPushService pushService;

    public CamdxPushController(CamdxPushService pushService) {
        this.pushService = pushService;
    }

    @PostMapping(path = "/{sourceCode}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<IngestionResult>> push(
            @PathVariable String sourceCode,
            @RequestHeader(name = PushSignatureVerifier.TIMESTAMP_HEADER, required = false) String timestamp,
            @RequestHeader(name = PushSignatureVerifier.SIGNATURE_HEADER, required = false) String signature,
            @RequestBody byte[] body) {
        IngestionResult result = pushService.receive(sourceCode, timestamp, signature, body);
        if (result.replayed()) {
            return ResponseEntity.ok(ApiResponse.ok("PUSH_REPLAYED", "Transaction was already received", result));
        }
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.ok("PUSH_ACCEPTED", "Transaction accepted", result));
    }
}
