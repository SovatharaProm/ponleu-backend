package com.ponleu.integration;

public record Received<T>(String transactionId, T body) {
}
