package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.DeleteResultResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.WithdrawnMember;
import com.single.snsanimal.member.WithdrawnMemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AdminWithdrawnMemberServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 20, 12, 0);

    @Mock WithdrawnMemberRepository withdrawnMemberRepository;

    AdminWithdrawnMemberService service;

    @BeforeEach
    void setUp() {
        service = new AdminWithdrawnMemberService(withdrawnMemberRepository,
                Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL));
    }

    private WithdrawnMember kept(long id, LocalDateTime withdrawnAt) {
        Member member = Member.signup("user" + id, "user" + id + "@test.com", "hash", "user" + id);
        ReflectionTestUtils.setField(member, "id", id);
        WithdrawnMember kept = WithdrawnMember.keep(member, withdrawnAt);
        ReflectionTestUtils.setField(kept, "id", id);
        return kept;
    }

    @Test
    void 모두_30일이_지났으면_삭제한다() {
        List<WithdrawnMember> targets = List.of(kept(1, NOW.minusDays(31)), kept(2, NOW.minusDays(30)));
        given(withdrawnMemberRepository.findAllById(any())).willReturn(targets);

        DeleteResultResponse result = service.delete(List.of(1L, 2L));

        assertThat(result.getDeletedCount()).isEqualTo(2);
        verify(withdrawnMemberRepository).deleteAllInBatch(targets);
    }

    @Test
    void 보관_30일이_안_된_항목이_하나라도_있으면_전부_거절() {
        given(withdrawnMemberRepository.findAllById(any()))
                .willReturn(List.of(kept(1, NOW.minusDays(31)), kept(2, NOW.minusDays(29))));

        assertThatThrownBy(() -> service.delete(List.of(1L, 2L)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.RETENTION_NOT_PASSED);
        verify(withdrawnMemberRepository, never()).deleteAllInBatch(any());
    }
}
