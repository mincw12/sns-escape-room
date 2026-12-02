package com.single.snsanimal.achievement;

import com.single.snsanimal.achievement.dto.AchievementResponse;
import com.single.snsanimal.achievement.dto.AchievementsResponse;
import com.single.snsanimal.achievement.dto.NewAchievementResponse;
import com.single.snsanimal.board.CommentRepository;
import com.single.snsanimal.board.PostLikeRepository;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageRepository;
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
 * 업적: 주기 · 내 업적 목록 · 새로 얻은 업적 알림 · 작성자 칭호 고르기.
 * 업적의 종류·이름·조건은 Achievement enum, 누가 언제 얻었는지는 member_achievement.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AchievementService {

    static final String HIDDEN_TITLE = "???";
    static final String HIDDEN_DESCRIPTION = "숨은 업적이에요. 얻으면 조건이 보여요.";

    private final MemberAchievementRepository repository;
    private final StageProgressRepository stageProgressRepository;
    private final StageRepository stageRepository;
    private final CommentRepository commentRepository;
    private final PostLikeRepository postLikeRepository;
    private final MemberTitleRepository memberTitleRepository;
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
        Counts counts = new Counts(memberId);
        List<AchievementResponse> items = Arrays.stream(Achievement.values())
                .map(a -> {
                    MemberAchievement got = earned.get(a);
                    boolean hide = a.isHidden() && got == null;
                    Progress progress = got == null && !hide ? progress(a, counts) : null;
                    return new AchievementResponse(
                            hide ? null : a.name(),
                            a.getCategory(),
                            a.getCategory().getLabel(),
                            hide ? HIDDEN_TITLE : a.getTitle(),
                            hide ? HIDDEN_DESCRIPTION : a.getDescription(),
                            a.isHidden(),
                            got != null,
                            got == null ? null : got.getEarnedAt(),
                            progress == null ? null : progress.current(),
                            progress == null ? null : progress.goal());
                })
                .toList();
        Achievement title = memberTitleRepository.findById(memberId).map(MemberTitle::getAchievement).orElse(null);
        return new AchievementsResponse(earned.size(), Achievement.values().length, items,
                title == null ? null : title.name(), title == null ? null : title.getTitle());
    }

    /** 진행도 (current / goal). current 는 goal 을 넘지 않는다 */
    private record Progress(int current, int goal) {
        static Progress of(long current, long goal) {
            return new Progress((int) Math.min(current, goal), (int) goal);
        }
    }

    /**
     * 숫자로 셀 수 있는 업적만 진행도가 있다 (못 얻은 것만, 숨은 업적은 얻기 전에는 감춘다 — 진행도로 조건이 드러나서).
     * '첫 ○○' 처럼 0 아니면 1 인 업적은 진행도 없음
     */
    private Progress progress(Achievement a, Counts counts) {
        return switch (a) {
            case HALFWAY -> Progress.of(counts.escapedInPart1(), Achievement.HALFWAY_STAGE);
            case PART1_CLEAR -> Progress.of(counts.escapedInPart1(), counts.stagesInPart1());
            case COMMENTS_10 -> Progress.of(counts.comments(), Achievement.COMMENTS_GOAL);
            case LIKES_RECEIVED_10 -> Progress.of(counts.likesReceived(), Achievement.LIKES_GOAL);
            default -> null;
        };
    }

    /** 진행도에 쓰는 개수. 필요한 것만, 한 번씩 센다 (화면에 진행도가 있는 업적이 없으면 쿼리도 없다) */
    private final class Counts {
        private final Long memberId;
        private Long escapedInPart1;
        private Long stagesInPart1;
        private Long comments;
        private Long likesReceived;

        Counts(Long memberId) {
            this.memberId = memberId;
        }

        long escapedInPart1() {
            if (escapedInPart1 == null) escapedInPart1 = stageProgressRepository.countEscapedInPart(memberId, 1);
            return escapedInPart1;
        }

        long stagesInPart1() {
            if (stagesInPart1 == null) stagesInPart1 = stageRepository.countByPartNo(1);
            return stagesInPart1;
        }

        long comments() {
            if (comments == null) comments = commentRepository.countByMemberIdAndDeletedAtIsNull(memberId);
            return comments;
        }

        long likesReceived() {
            if (likesReceived == null) likesReceived = postLikeRepository.countReceivedByAuthor(memberId);
            return likesReceived;
        }
    }

    /**
     * 작성자 칭호 고르기 (얻은 업적만, 숨은 업적도 된다). 이미 있으면 바꾼다
     * @param code Achievement 이름. 모르는 이름이거나 얻지 않은 업적이면 ACHIEVEMENT_NOT_EARNED
     */
    @Transactional
    public void chooseTitle(Long memberId, String code) {
        Achievement achievement = Arrays.stream(Achievement.values())
                .filter(a -> a.name().equals(code))
                .findFirst()
                .filter(a -> repository.existsByMemberIdAndAchievement(memberId, a))
                .orElseThrow(() -> new BusinessException(ErrorCode.ACHIEVEMENT_NOT_EARNED));
        LocalDateTime now = LocalDateTime.now(clock);
        memberTitleRepository.findById(memberId).ifPresentOrElse(
                title -> title.change(achievement, now),
                () -> memberTitleRepository.save(MemberTitle.of(memberId, achievement, now)));
    }

    /** 칭호 끄기 (없어도 성공) */
    @Transactional
    public void clearTitle(Long memberId) {
        memberTitleRepository.findById(memberId).ifPresent(memberTitleRepository::delete);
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
