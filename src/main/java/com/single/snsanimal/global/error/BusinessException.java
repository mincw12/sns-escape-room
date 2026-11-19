package com.single.snsanimal.global.error;

import lombok.Getter;

/**
 * 서비스 로직에서 규칙 위반 시 던지는 예외. GlobalExceptionHandler 가 ErrorCode 로 응답을 만든다.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }
}
