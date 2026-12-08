package com.ponleu.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ponleu.enums.ResponseStatus;
import com.ponleu.exception.ErrorCode;
import com.ponleu.model.ListQuery;
import java.util.List;
import org.springframework.data.domain.Page;

public record ApiResponse<T>(ResponseStatus status, String code, String message, T data,
                             @JsonInclude(JsonInclude.Include.NON_NULL) PageMeta meta,
                             @JsonInclude(JsonInclude.Include.NON_NULL) PageLinks links,
                             List<FieldViolation> errors) {

    public static <T> ApiResponse<T> ok(T data) {
        return ok("OK", "Success", data);
    }

    public static <T> ApiResponse<T> ok(String code, String message, T data) {
        return new ApiResponse<>(ResponseStatus.SUCCESS, code, message, data, null, null, List.of());
    }

    public static <T> ApiResponse<List<T>> page(Page<T> page, ListQuery query) {
        return new ApiResponse<>(ResponseStatus.SUCCESS, "OK", "Success", page.getContent(), PageMeta.of(page), PageLinks.of(page, query), List.of());
    }

    public static ApiResponse<Void> error(ErrorCode code, String message, List<FieldViolation> errors) {
        return new ApiResponse<>(ResponseStatus.ERROR, code.name(), message, null, null, null, errors);
    }
}
