package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminReauthRequest;
import com.single.snsanimal.admin.dto.AdminReauthResponse;
import com.single.snsanimal.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDateTime;

/** 관리자 비밀번호 다시 확인 (AdminReauth). 바꾸는 관리자 작업 전에 한 번, 10분 동안 유지 */
@Tag(name = "Admin - Reauth", description = "관리자 비밀번호 다시 확인")
@RestController
@RequestMapping("/api/admin/reauth")
@RequiredArgsConstructor
public class AdminReauthController {

    private final AdminReauth adminReauth;
    private final Clock clock;

    @Operation(summary = "관리자 비밀번호 다시 확인", description = """
            바꾸는 관리자 API(GET 이 아닌 /api/admin/**)는 최근 10분 안에 이 확인을 거쳐야 한다 (아니면 ADMIN_014).
            Swagger 로 방 콘텐츠를 넣을 때도 먼저 이걸 부른다. validUntil = 확인이 유지되는 시각.
            MEMBER_008 비밀번호 틀림 · AUTH_008 15분에 5번 틀림""")
    @PostMapping
    public AdminReauthResponse reauth(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody AdminReauthRequest request) {
        var until = adminReauth.confirm(me.memberId(), request.getPassword());
        return new AdminReauthResponse(LocalDateTime.ofInstant(until, clock.getZone()));
    }
}
