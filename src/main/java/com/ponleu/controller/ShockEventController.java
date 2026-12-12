package com.ponleu.controller;

import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.ShockEventResponse;
import com.ponleu.model.PushReceipt;
import com.ponleu.security.PushSignatureVerifier;
import com.ponleu.service.ShockEventIntakeService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/camdx/shock-events")
public class ShockEventController {

    private final ShockEventIntakeService intake;

    public ShockEventController(ShockEventIntakeService intake) {
        this.intake = intake;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<ShockEventResponse>> push(
            @RequestHeader(name = PushSignatureVerifier.CLIENT_HEADER, required = false) String clientId,
            @RequestHeader(name = PushSignatureVerifier.TIMESTAMP_HEADER, required = false) String timestamp,
            @RequestHeader(name = PushSignatureVerifier.SIGNATURE_HEADER, required = false) String signature,
            @RequestBody byte[] body) {
        PushReceipt receipt = intake.receive(clientId, timestamp, signature, body);
        if (receipt.alreadyReceived()) {
            return ResponseEntity.ok(ApiResponse.ok("SHOCK_EVENT_ALREADY_RECEIVED", "This shock event was already received", receipt.event()));
        }
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ApiResponse.ok("SHOCK_EVENT_ACCEPTED", "Shock event accepted; PONLEU is gathering its data through CamDX", receipt.event()));
    }
}
