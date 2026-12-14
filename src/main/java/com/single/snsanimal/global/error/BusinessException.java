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

    /** 같은 코드에 자세한 이유를 붙인다 (예: 해독할 글의 몇째 줄이 왜 틀렸는지) */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
}
