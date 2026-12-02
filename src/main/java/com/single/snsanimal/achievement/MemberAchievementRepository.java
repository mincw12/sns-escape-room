package com.single.snsanimal.achievement;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface MemberAchievementRepository extends JpaRepository<MemberAchievement, Long> {

    /**
     * 업적 주기 (이미 있으면 아무것도 안 함). 좋아요와 같은 방식 (PostLikeRepository.insertIfAbsent 참고).
     * @return 1 = 새로 얻음, 0 = 이미 있었음
     */
    @Modifying
    @Query(value = """
            INSERT IGNORE INTO member_achievement (member_id, achievement, earned_at)
            VALUES (:memberId, :achievement, :now)
            """, nativeQuery = true)
    int insertIfAbsent(@Param("memberId") Long memberId, @Param("achievement") String achievement,
                       @Param("now") LocalDateTime now);

    List<MemberAchievement> findByMemberId(Long memberId);

    boolean existsByMemberIdAndAchievement(Long memberId, Achievement achievement);

    /** 아직 화면에 알리지 않은 업적 (얻은 순) */
    List<MemberAchievement> findByMemberIdAndNotifiedAtIsNullOrderByEarnedAtAscIdAsc(Long memberId);
}
