package com.single.snsanimal.achievement;

import com.single.snsanimal.achievement.dto.AchievementResponse;
import com.single.snsanimal.achievement.dto.AchievementsResponse;
import com.single.snsanimal.achievement.dto.NewAchievementResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 업적: 주기 · 내 업적 목록 · 새로 얻은 업적 알림.
 * 업적의 종류·이름·조건은 Achievement enum, 누가 언제 얻었는지는 member_achievement.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AchievementService {

    static final String HIDDEN_TITLE = "???";
    static final String HIDDEN_DESCRIPTION = "숨은 업적이에요. 얻으면 조건이 보여요.";

    private final MemberAchievementRepository repository;
    private final Clock clock;

    /**
     * 업적 주기. 이미 있으면 아무것도 하지 않는다 (DB 에서 한 번에 처리해서 동시에 두 번 불러도 충돌 없음).
     * 부르는 쪽(이벤트를 알린 서비스)의 트랜잭션 안에서 실행된다
     * @return 이번에 새로 얻었는지
     */
    @Transactional
    public boolean grant(Long memberId, Achievement achievement, LocalDateTime at) {
        return repository.insertIfAbsent(memberId, achievement.name(), at) > 0;
    }

    /**
     * 내 업적 창: 모든 업적 (enum 순서) + 얻었는지 · 얻은 시각.
     * 숨은 업적은 얻기 전에는 이름·조건·코드를 감춘다 (코드 이름만으로도 조건이 드러나서)
     */
    public AchievementsResponse myAchievements(Long memberId) {
        Map<Achievement, MemberAchievement> earned = repository.findByMemberId(memberId).stream()
                .collect(Collectors.toMap(MemberAchievement::getAchievement, Function.identity()));
        List<AchievementResponse> items = Arrays.stream(Achievement.values())
                .map(a -> {
                    MemberAchievement got = earned.get(a);
                    boolean hide = a.isHidden() && got == null;
                    return new AchievementResponse(
                            hide ? null : a.name(),
                            a.getCategory(),
                            a.getCategory().getLabel(),
                            hide ? HIDDEN_TITLE : a.getTitle(),
                            hide ? HIDDEN_DESCRIPTION : a.getDescription(),
                            a.isHidden(),
                            got != null,
                            got == null ? null : got.getEarnedAt());
                })
                .toList();
        return new AchievementsResponse(earned.size(), Achievement.values().length, items);
    }

    /**
     * 아직 화면에 알리지 않은 업적을 돌려주고 '알림' 으로 표시한다 (토스트는 한 번만 뜬다).
     * 좋아요처럼 남이 해 준 일로 얻은 업적도 다음에 화면을 열 때 알린다
     */
    @Transactional
    public List<NewAchievementResponse> takeNew(Long memberId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return repository.findByMemberIdAndNotifiedAtIsNullOrderByEarnedAtAscIdAsc(memberId).stream()
                .map(got -> {
                    got.markNotified(now);
                    return new NewAchievementResponse(got.getAchievement().name(), got.getAchievement().getTitle());
                })
                .toList();
    }
}
