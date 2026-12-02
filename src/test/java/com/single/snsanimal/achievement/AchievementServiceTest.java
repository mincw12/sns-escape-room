package com.single.snsanimal.achievement;

import com.single.snsanimal.achievement.dto.AchievementResponse;
import com.single.snsanimal.achievement.dto.AchievementsResponse;
import com.single.snsanimal.achievement.dto.NewAchievementResponse;
import com.single.snsanimal.board.CommentRepository;
import com.single.snsanimal.board.PostLikeRepository;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class AchievementServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 12, 0);

    @Mock MemberAchievementRepository repository;
    @Mock StageProgressRepository stageProgressRepository;
    @Mock StageRepository stageRepository;
    @Mock CommentRepository commentRepository;
    @Mock PostLikeRepository postLikeRepository;
    AchievementService service;

    @BeforeEach
    void setUp() {
        service = new AchievementService(repository, stageProgressRepository, stageRepository,
                commentRepository, postLikeRepository, Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL));
    }

    private static MemberAchievement got(Achievement achievement, LocalDateTime earnedAt) {
        MemberAchievement row = BeanUtils.instantiateClass(MemberAchievement.class);
        ReflectionTestUtils.setField(row, "achievement", achievement);
        ReflectionTestUtils.setField(row, "earnedAt", earnedAt);
        return row;
    }

    @Test
    void 새로_얻었을_때만_true() {
        given(repository.insertIfAbsent(1L, "FIRST_STEP", NOW)).willReturn(1, 0);

        assertThat(service.grant(1L, Achievement.FIRST_STEP, NOW)).isTrue();
        assertThat(service.grant(1L, Achievement.FIRST_STEP, NOW)).isFalse();
    }

    @Test
    void 모든_업적을_순서대로_보여_주고_얻은_것에는_시각() {
        LocalDateTime earned = NOW.minusDays(1);
        given(repository.findByMemberId(1L)).willReturn(List.of(got(Achievement.FIRST_STEP, earned)));

        AchievementsResponse res = service.myAchievements(1L);

        assertThat(res.getTotal()).isEqualTo(Achievement.values().length);
        assertThat(res.getEarnedCount()).isEqualTo(1);
        AchievementResponse first = res.getItems().get(0);
        assertThat(first.getCode()).isEqualTo("FIRST_STEP");
        assertThat(first.getEarned()).isTrue();
        assertThat(first.getEarnedAt()).isEqualTo(earned);
        AchievementResponse second = res.getItems().get(1);
        assertThat(second.getTitle()).isEqualTo("반환점"); // 못 얻은 보통 업적은 이름·조건을 보여 준다
        assertThat(second.getEarned()).isFalse();
    }

    @Test
    void 못_얻은_숨은_업적은_코드_이름_조건을_감춘다() {
        given(repository.findByMemberId(1L)).willReturn(List.of(got(Achievement.QUESTIONS_100, NOW)));

        List<AchievementResponse> hidden = service.myAchievements(1L).getItems().stream()
                .filter(AchievementResponse::getHidden).toList();

        AchievementResponse locked = hidden.stream().filter(a -> !a.getEarned()).findFirst().orElseThrow();
        assertThat(locked.getCode()).isNull();
        assertThat(locked.getTitle()).isEqualTo("???");
        assertThat(locked.getDescription()).doesNotContain("자정");
        AchievementResponse open = hidden.stream().filter(AchievementResponse::getEarned).findFirst().orElseThrow();
        assertThat(open.getTitle()).isEqualTo("질문왕"); // 얻은 숨은 업적은 보여 준다
    }

    @Test
    void 셀_수_있는_업적은_못_얻었을_때_진행도를_보여_준다() {
        given(repository.findByMemberId(1L)).willReturn(List.of(got(Achievement.FIRST_STEP, NOW)));
        given(stageProgressRepository.countEscapedInPart(1L, 1)).willReturn(2L);
        given(stageRepository.countByPartNo(1)).willReturn(7L);
        given(commentRepository.countByMemberIdAndDeletedAtIsNull(1L)).willReturn(12L); // 목표를 넘겨도 10 까지만
        given(postLikeRepository.countReceivedByAuthor(1L)).willReturn(3L);

        java.util.Map<String, AchievementResponse> byCode = service.myAchievements(1L).getItems().stream()
                .filter(a -> a.getCode() != null)
                .collect(java.util.stream.Collectors.toMap(AchievementResponse::getCode, a -> a));

        assertThat(byCode.get("HALFWAY")).extracting(AchievementResponse::getProgress, AchievementResponse::getGoal)
                .containsExactly(2, 4);
        assertThat(byCode.get("PART1_CLEAR")).extracting(AchievementResponse::getProgress, AchievementResponse::getGoal)
                .containsExactly(2, 7);
        assertThat(byCode.get("COMMENTS_10").getProgress()).isEqualTo(10);
        assertThat(byCode.get("LIKES_RECEIVED_10").getProgress()).isEqualTo(3);
        assertThat(byCode.get("FIRST_STEP").getProgress()).isNull();  // 얻은 업적은 진행도 대신 날짜
        assertThat(byCode.get("FIRST_POST").getProgress()).isNull();  // 0 아니면 1 인 업적
    }

    @Test
    void 못_얻은_숨은_업적은_진행도도_감춘다() {
        given(repository.findByMemberId(1L)).willReturn(List.of());

        assertThat(service.myAchievements(1L).getItems().stream().filter(AchievementResponse::getHidden))
                .allSatisfy(a -> assertThat(a.getProgress()).isNull());
    }

    @Test
    void 새_업적은_한_번만_알린다() {
        MemberAchievement row = got(Achievement.FIRST_POST, NOW);
        given(repository.findByMemberIdAndNotifiedAtIsNullOrderByEarnedAtAscIdAsc(1L)).willReturn(List.of(row));

        List<NewAchievementResponse> news = service.takeNew(1L);

        assertThat(news).extracting(NewAchievementResponse::getTitle).containsExactly("첫 글");
        assertThat(row.getNotifiedAt()).isEqualTo(NOW); // 알린 것으로 표시 → 다음에는 안 나온다
    }
}
