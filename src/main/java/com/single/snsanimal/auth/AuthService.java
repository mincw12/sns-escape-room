package com.single.snsanimal.auth;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.global.security.JwtProperties;
import com.single.snsanimal.global.security.JwtProvider;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.SanctionPolicy;
import com.single.snsanimal.member.SignupPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * 로그인 · 토큰 재발급 · 로그아웃.
 * - Access: JWT 30분 (JwtProvider)
 * - Refresh: 무작위 32바이트 문자열 14일. DB에는 SHA-256 해시만 저장, 사용할 때마다 교체(rotation)
 *   (JWT 로 만들지 않는 이유: 어차피 DB에서 찾아 확인·삭제해야 하므로 서명이 필요 없고, 짧고 단순하다)
 */
@Service
@Transactional(readOnly = true)
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final SignupPolicy signupPolicy;
    private final JwtProvider jwtProvider;
    private final JwtProperties jwtProperties;
    private final SanctionPolicy sanctionPolicy;
    private final LoginAttemptLimiter attemptLimiter;
    private final Clock clock;
    /** 없는 아이디로 로그인할 때도 비밀번호 비교를 한 번 해서 응답 시간 차이로 아이디 존재 여부가 드러나지 않게 한다 */
    private final String dummyPasswordHash;

    public AuthService(MemberRepository memberRepository, RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder, SignupPolicy signupPolicy, JwtProvider jwtProvider,
                       JwtProperties jwtProperties, SanctionPolicy sanctionPolicy, LoginAttemptLimiter attemptLimiter,
                       Clock clock) {
        this.memberRepository = memberRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.signupPolicy = signupPolicy;
        this.jwtProvider = jwtProvider;
        this.jwtProperties = jwtProperties;
        this.sanctionPolicy = sanctionPolicy;
        this.attemptLimiter = attemptLimiter;
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    /**
     * 아이디·비밀번호 확인 후 토큰 발급.
     * 아이디가 없든, 비밀번호가 틀리든, 탈퇴 회원(password = null)이든 모두 같은 에러(AUTH_001).
     * 계정 정지는 비밀번호가 맞은 뒤에만 알린다 (AUTH_007) — 먼저 알리면 아이디 존재 여부가 드러난다.
     * 실패 횟수 제한: 아이디마다 15분에 5번, IP 마다 15분에 20번 (AUTH_008, 아이디가 없어도 똑같이 센다).
     * 막힌 동안에는 비밀번호를 비교하지 않는다 (대입 공격이 서버의 BCrypt 계산을 계속 쓰지 못하게).
     * @param clientIp 접속 IP. 모르면 null (IP 제한을 건너뛴다)
     */
    @Transactional
    public AuthTokens login(String rawLoginId, String rawPassword, String clientIp) {
        String loginId = signupPolicy.normalizeLoginId(rawLoginId);
        String idKey = LoginAttemptLimiter.loginIdKey(loginId);
        String ipKey = clientIp == null ? null : LoginAttemptLimiter.ipKey(clientIp);
        attemptLimiter.assertAllowed(idKey, LoginAttemptLimiter.MAX_FAILURES_PER_LOGIN_ID);
        attemptLimiter.assertAllowed(ipKey, LoginAttemptLimiter.MAX_FAILURES_PER_IP);

        Optional<Member> found = memberRepository.findByLoginId(loginId);
        String storedHash = found.map(Member::getPassword).orElse(null);

        boolean matches = passwordEncoder.matches(rawPassword, storedHash != null ? storedHash : dummyPasswordHash);
        if (found.isEmpty() || storedHash == null || !matches) {
            attemptLimiter.recordFailure(idKey);
            attemptLimiter.recordFailure(ipKey);
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }
        attemptLimiter.reset(idKey);
        Member member = found.get();
        if (sanctionPolicy.isSuspended(member.getId())) {
            throw new BusinessException(ErrorCode.ACCOUNT_SUSPENDED);
        }
        member.recordLogin(now());
        return issueTokens(member);
    }

    /**
     * Refresh 토큰으로 Access 재발급 + Refresh 교체.
     * 회원 상태·권한을 DB에서 다시 읽어 토큰에 담으므로, 그 사이 바뀐 값(예: 관리자 지정)은 재발급 때 반영된다.
     * noRollbackFor: 만료된 토큰을 지운 뒤 예외를 던지는데, 롤백되면 지운 게 취소된다.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public AuthTokens reissue(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        String hash = sha256(rawRefreshToken);
        RefreshToken token = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));

        // 한 번 쓴 토큰은 바로 삭제 (탈취된 토큰을 나중에 다시 써도 통하지 않게).
        // 같은 토큰으로 동시에 두 번 요청하면 둘 다 위에서 조회에 성공할 수 있으므로,
        // 실제로 행을 지운 요청(삭제 건수 1) 하나만 통과시킨다.
        if (refreshTokenRepository.deleteByTokenHash(hash) == 0) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        if (token.isExpired(now())) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        Member member = token.getMember();
        if (member.getPassword() == null) { // 탈퇴 회원
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        // 계정 정지: 쓴 토큰은 위에서 이미 지웠으므로 이 기기는 로그아웃된다 (정지할 때 모든 토큰도 지운다)
        if (sanctionPolicy.isSuspended(member.getId())) {
            throw new BusinessException(ErrorCode.ACCOUNT_SUSPENDED);
        }
        return issueTokens(member);
    }

    /** 이 기기만 로그아웃. 토큰이 없거나 이미 지워졌어도 성공으로 처리 */
    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokenRepository.deleteByTokenHash(sha256(rawRefreshToken));
        }
    }

    private AuthTokens issueTokens(Member member) {
        String refreshToken = newRefreshToken();
        refreshTokenRepository.save(RefreshToken.issue(
                member, sha256(refreshToken), now().plus(jwtProperties.refreshTokenTtl())));
        return new AuthTokens(
                jwtProvider.createAccessToken(member),
                jwtProvider.accessTokenTtlSeconds(),
                refreshToken,
                jwtProperties.refreshTokenTtl().toSeconds(),
                member.getStatus(),
                member.getNickname());
    }

    private static String newRefreshToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Refresh 토큰은 무작위 32바이트라 추측이 불가능하므로 BCrypt 같은 느린 해시가 필요 없다.
     * (비밀번호·비밀 질문 답처럼 사람이 정한 짧은 값만 느린 해시로 대입 공격을 늦춘다)
     */
    static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
