package com.single.snsanimal;

import com.single.snsanimal.achievement.MemberAchievementRepository;
import com.single.snsanimal.board.Post;
import com.single.snsanimal.board.PostLikeRepository;
import com.single.snsanimal.board.PostRepository;
import com.single.snsanimal.board.PostViewRepository;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * "이미 있으면 아무것도 안 함" 네이티브 쿼리(좋아요 · 조회 기록 · 업적)가 실제 MySQL 드라이버에서
 * 새로 넣었을 때 1, 이미 있을 때 0 을 돌려주는지 확인한다 (단위 테스트의 가짜 저장소로는 알 수 없다).
 * 서비스가 이 값으로 "새로 눌렀을 때만" 이벤트를 알리기 때문이다.
 * 테스트가 끝나면 되돌린다 (@Transactional) — 로컬 DB 에 남지 않는다.
 */
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@EnabledIf(value = "com.single.snsanimal.SnsanimalApplicationTests#dockerRunning",
        disabledReason = "Docker 가 꺼져 있어 DB 를 띄울 수 없음")
@Transactional
class InsertIfAbsentQueryTest {

    @Autowired MemberRepository memberRepository;
    @Autowired PostRepository postRepository;
    @Autowired PostLikeRepository postLikeRepository;
    @Autowired PostViewRepository postViewRepository;
    @Autowired MemberAchievementRepository memberAchievementRepository;

    private final LocalDateTime now = LocalDateTime.of(2026, 12, 3, 12, 0);

    private Member newMember() {
        String suffix = Integer.toString(ThreadLocalRandom.current().nextInt(1_000_000, 9_999_999));
        return memberRepository.save(Member.signup("t" + suffix, "t" + suffix + "@test.local", "hash", "t" + suffix));
    }

    @Test
    void 좋아요는_처음_넣을_때만_1() {
        Member author = newMember();
        Member liker = newMember();
        Post post = postRepository.save(Post.writeToAllBoard(author, "제목", "본문"));

        assertThat(postLikeRepository.insertIfAbsent(post.getId(), liker.getId(), now)).isEqualTo(1);
        assertThat(postLikeRepository.insertIfAbsent(post.getId(), liker.getId(), now)).isZero();
        assertThat(postLikeRepository.countByPostId(post.getId())).isEqualTo(1);
    }

    @Test
    void 조회_기록은_처음_넣을_때만_1() {
        Member author = newMember();
        Member viewer = newMember();
        Post post = postRepository.save(Post.writeToAllBoard(author, "제목", "본문"));

        assertThat(postViewRepository.insertIfAbsent(post.getId(), viewer.getId(), now)).isEqualTo(1);
        assertThat(postViewRepository.insertIfAbsent(post.getId(), viewer.getId(), now)).isZero();
        assertThat(postViewRepository.countByPostId(post.getId())).isEqualTo(1);
    }

    @Test
    void 업적은_처음_줄_때만_1() {
        Member member = newMember();

        assertThat(memberAchievementRepository.insertIfAbsent(member.getId(), "FIRST_POST", now)).isEqualTo(1);
        assertThat(memberAchievementRepository.insertIfAbsent(member.getId(), "FIRST_POST", now)).isZero();
        assertThat(memberAchievementRepository.findByMemberId(member.getId())).hasSize(1);
    }
}
