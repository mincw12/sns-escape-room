package com.single.snsanimal.devtools;

import com.single.snsanimal.devtools.dto.DevAccountResponse;
import com.single.snsanimal.devtools.dto.DevMoveRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 개발용 방탈출 테스트 API. 운영(prod)에는 없다. 관리자만 (SecurityConfig: /api/dev/** = 지금도 관리자인 ACTIVE 회원).
 * 바꿀 수 있는 것은 테스트 계정(test.local · demo.local)의 1부 진행뿐이다.
 */
@Profile("!prod")
@Tag(name = "Dev", description = "개발용: 방탈출 테스트 (운영에는 없음)")
@RestController
@RequestMapping("/api/dev/rooms")
@RequiredArgsConstructor
public class DevRoomController {

    private final DevRoomService devRoomService;

    @Operation(summary = "테스트 계정과 지금 단계", description = "stageNo 8 = 1부 클리어")
    @GetMapping("/accounts")
    public List<DevAccountResponse> accounts() {
        return devRoomService.accounts();
    }

    @Operation(summary = "단계 이동", description = "앞 단계는 탈출, 고른 단계는 처음부터 진행 중, 뒤 단계 기록은 지운다. stageNo 8 = 클리어")
    @PostMapping("/accounts/{memberId}/move")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void move(@PathVariable Long memberId, @Valid @RequestBody DevMoveRequest request) {
        devRoomService.moveTo(memberId, request.getStageNo());
    }

    @Operation(summary = "지금 단계 처음부터", description = "시도 횟수 · 연 힌트 · 대화 · 바다거북 스프 질문 기록을 초기화")
    @PostMapping("/accounts/{memberId}/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@PathVariable Long memberId) {
        devRoomService.resetCurrent(memberId);
    }
}
