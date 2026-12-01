package com.single.snsanimal.achievement;

import com.single.snsanimal.achievement.dto.AchievementsResponse;
import com.single.snsanimal.achievement.dto.NewAchievementResponse;
import com.single.snsanimal.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 업적 (내 정보 화면의 업적 창 + 얻었을 때 토스트). ACTIVE 회원 누구나 (1단계 전에도) */
@Tag(name = "Achievement", description = "업적: 내 업적 목록 · 새로 얻은 업적 알림")
@RestController
@RequestMapping("/api/achievements")
@RequiredArgsConstructor
public class AchievementController {

    private final AchievementService achievementService;

    @Operation(summary = "내 업적", description = """
            모든 업적과 얻었는지 · 얻은 시각 (화면에 보일 순서). 숨은 업적은 얻기 전에는 code = null, title = "???" """)
    @GetMapping
    public AchievementsResponse myAchievements(@AuthenticationPrincipal AuthMember me) {
        return achievementService.myAchievements(me.memberId());
    }

    @Operation(summary = "새로 얻은 업적 받기", description = """
            아직 알리지 않은 업적을 돌려주고 알린 것으로 표시한다 (토스트가 한 번만 뜨게). 상태를 바꾸므로 POST""")
    @PostMapping("/new")
    public List<NewAchievementResponse> takeNew(@AuthenticationPrincipal AuthMember me) {
        return achievementService.takeNew(me.memberId());
    }
}
