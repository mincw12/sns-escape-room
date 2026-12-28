package com.single.snsanimal.admin;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.Comparator;
import java.util.Set;

/**
 * 관리자 콘텐츠 JSON 읽기 · 쓰기 (PLAN.md 6-7). 읽을 때 Bean Validation 까지 해서 무엇이 틀렸는지 한 줄로 알린다 (ADMIN_027).
 * 컨트롤러의 @Valid 대신 여기서 하는 까닭: 버전 되돌리기처럼 DB 에 남긴 JSON 도 같은 검사를 거쳐야 해서
 */
@Component
@RequiredArgsConstructor
public class ContentJson {

    private final JsonMapper jsonMapper;
    private final Validator validator;

    public <T> T read(String json, Class<T> type) {
        if (json == null || json.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_CONTENT, "내용이 비어 있습니다.");
        }
        T value;
        try {
            value = jsonMapper.readValue(json, type);
        } catch (JacksonException e) {
            throw new BusinessException(ErrorCode.INVALID_CONTENT, describe(e));
        }
        if (value == null) {
            throw new BusinessException(ErrorCode.INVALID_CONTENT, "내용이 비어 있습니다.");
        }
        Set<ConstraintViolation<T>> violations = validator.validate(value);
        violations.stream()
                .min(Comparator.comparing(v -> v.getPropertyPath().toString()))
                .ifPresent(v -> {
                    throw new BusinessException(ErrorCode.INVALID_CONTENT, v.getPropertyPath() + ": " + v.getMessage());
                });
        return value;
    }

    /**
     * JSON 오류를 관리자가 고칠 수 있게: 어느 칸(경로)인지, 아니면 몇째 줄인지. 클래스 이름 같은 내부 정보는 빼고 알린다
     */
    static String describe(JacksonException e) {
        String path = e.getPath().stream()
                .map(r -> r.getPropertyName() != null ? r.getPropertyName() : "[" + r.getIndex() + "]")
                .reduce("", (a, b) -> b.startsWith("[") || a.isEmpty() ? a + b : a + "." + b);
        if (!path.isEmpty()) {
            return "'" + path + "' 칸이 비었거나 형식이 맞지 않습니다.";
        }
        var at = e.getLocation();
        return at != null && at.getLineNr() > 0
                ? "JSON 을 읽지 못했습니다 (" + at.getLineNr() + "줄 " + at.getColumnNr() + "칸)."
                : "JSON 을 읽지 못했습니다.";
    }

    /** 사람이 읽고 고치기 좋게 들여 쓴 JSON */
    public String write(Object value) {
        return jsonMapper.writer().with(SerializationFeature.INDENT_OUTPUT).writeValueAsString(value);
    }
}
