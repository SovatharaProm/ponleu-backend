package com.ponleu.dto.response;

public record UserCredentialsResponse(UserDetailResponse account, String temporaryPassword) {

    public static UserCredentialsResponse of(UserDetailResponse account, String temporaryPassword) {
        return new UserCredentialsResponse(account, temporaryPassword);
    }
}
