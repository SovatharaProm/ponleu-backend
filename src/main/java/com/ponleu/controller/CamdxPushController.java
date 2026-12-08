package com.ponleu.controller;

import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.PushResult;
import com.ponleu.model.PushReceipt;
import com.ponleu.security.PushSignatureVerifier;
import com.ponleu.service.CamdxPushService;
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
    public ResponseEntity<ApiResponse<PushResult>> push(
            @PathVariable String sourceCode,
            @RequestHeader(name = PushSignatureVerifier.TIMESTAMP_HEADER, required = false) String timestamp,
            @RequestHeader(name = PushSignatureVerifier.SIGNATURE_HEADER, required = false) String signature,
            @RequestBody byte[] body) {
        PushReceipt receipt = pushService.receive(sourceCode, timestamp, signature, body);
        if (receipt.alreadyProcessed()) {
            return ResponseEntity.ok(ApiResponse.ok("TRANSACTION_ALREADY_PROCESSED", "Transaction was already received", receipt.result()));
        }
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.ok("PUSH_ACCEPTED", "Transaction accepted", receipt.result()));
    }
}
