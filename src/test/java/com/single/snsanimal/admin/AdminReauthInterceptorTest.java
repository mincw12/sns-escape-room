package com.single.snsanimal.admin;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.member.MemberStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AdminReauthInterceptorTest {

    @Mock AdminReauth adminReauth;
    AdminReauthInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new AdminReauthInterceptor(adminReauth);
        AuthMember admin = new AuthMember(1L, MemberRole.ADMIN, MemberStatus.ACTIVE);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, admin.authorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private boolean call(String method) {
        return interceptor.preHandle(new MockHttpServletRequest(method, "/api/admin/stages/1/words"),
                new MockHttpServletResponse(), new Object());
    }

    @Test
    void 읽기_요청은_확인하지_않는다() {
        assertThat(call("GET")).isTrue();
        verify(adminReauth, never()).assertConfirmed(anyLong());
    }

    @Test
    void 바꾸는_요청은_최근에_비밀번호를_확인해야_한다() {
        willThrow(new BusinessException(ErrorCode.ADMIN_REAUTH_REQUIRED)).given(adminReauth).assertConfirmed(1L);

        for (String method : new String[]{"POST", "PUT", "DELETE"}) {
            assertThatThrownBy(() -> call(method))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.ADMIN_REAUTH_REQUIRED);
        }
    }

    @Test
    void 확인했으면_통과한다() {
        assertThat(call("PUT")).isTrue();
        verify(adminReauth).assertConfirmed(1L);
    }
}
