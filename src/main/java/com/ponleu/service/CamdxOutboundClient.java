package com.ponleu.service;

import com.ponleu.config.CamdxProperties;
import com.ponleu.enums.SourceCode;
import java.net.http.HttpClient;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class CamdxOutboundClient {

    public static final String CLIENT_HEADER = "X-Camdx-Client";
    public static final String API_KEY_HEADER = "X-Api-Key";

    private final CamdxProperties.Outbound outbound;
    private final RestClient http;

    public CamdxOutboundClient(CamdxProperties properties) {
        this.outbound = properties.outbound();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(outbound.connectTimeout()).build());
        requestFactory.setReadTimeout(outbound.readTimeout());
        this.http = RestClient.builder().baseUrl(outbound.baseUrl().toString()).requestFactory(requestFactory).build();
    }

    public String send(SourceCode target, byte[] body) {
        String path = target == SourceCode.MLVT ? outbound.mlvtPath() : outbound.idpoorPath();
        String response = http.post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .header(CLIENT_HEADER, outbound.clientId())
                .header(API_KEY_HEADER, outbound.apiKey())
                .body(body)
                .retrieve()
                .body(String.class);
        return response == null ? "" : response;
    }
}
