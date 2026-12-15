package com.cinema.booking.common.exception;

import java.util.List;
import java.util.Map;
import lombok.Getter;

@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;
    private final List<Map<String, Object>> details;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getDefaultMessage());
        this.errorCode = errorCode;
        this.details = List.of();
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.details = List.of();
    }

    public BusinessException(ErrorCode errorCode, String message, List<Map<String, Object>> details) {
        super(message);
        this.errorCode = errorCode;
        this.details = details == null ? List.of() : details;
    }

    public BusinessException(ErrorCode errorCode, String message, Map<String, Object> detail) {
        this(errorCode, message, detail == null ? List.of() : List.of(detail));
    }
}
