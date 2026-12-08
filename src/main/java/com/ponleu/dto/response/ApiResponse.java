package com.ponleu.dto.response;

import com.ponleu.enums.ResponseStatus;
import com.ponleu.exception.ErrorCode;
import java.util.List;

public record ApiResponse<T>(ResponseStatus status, String code, String message, T data, List<FieldViolation> errors) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(ResponseStatus.SUCCESS, "OK", "Success", data, List.of());
    }

    public static <T> ApiResponse<T> ok(String code, String message, T data) {
        return new ApiResponse<>(ResponseStatus.SUCCESS, code, message, data, List.of());
    }

    public static ApiResponse<Void> error(ErrorCode code, String message, List<FieldViolation> errors) {
        return new ApiResponse<>(ResponseStatus.ERROR, code.name(), message, null, errors);
    }
}
