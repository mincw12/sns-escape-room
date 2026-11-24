package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.StageAnswerRequest;
import com.single.snsanimal.admin.dto.StageAnswerResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** /api/admin/** 는 ADMIN 만 (SecurityConfig) */
@Tag(name = "Admin - Stage", description = "관리자: 방 정답 등록")
@RestController
@RequestMapping("/api/admin/stages")
@RequiredArgsConstructor
public class AdminStageController {

    private final AdminStageService adminStageService;

    @Operation(summary = "방 정답 등록", description = """
            공백 제거·소문자로 정규화해서 저장한다. 응답에는 정답 값 없이 그 방의 정답 개수만 담는다.
            한 방에 여러 표기를 등록할 수 있다. ADMIN_002 방 없음 · ADMIN_003 이미 등록됨""")
    @PostMapping("/{stageId}/answers")
    @ResponseStatus(HttpStatus.CREATED)
    public StageAnswerResponse addAnswer(@PathVariable Long stageId,
                                         @Valid @RequestBody StageAnswerRequest request) {
        return adminStageService.addAnswer(stageId, request.getAnswer());
    }
}
