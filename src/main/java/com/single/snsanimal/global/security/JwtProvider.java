package com.single.snsanimal.global.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.member.MemberStatus;
import org.springframework.stereotype.Component;

import java.text.ParseException;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;

/**
 * Access 토큰(JWT, HS256) 생성·검증.
 * 담는 값: sub = memberId, role, status, iat(발급), exp(만료)
 * 토큰 내용은 누구나 base64 로 열어볼 수 있으므로 비밀번호·이메일 같은 값은 넣지 않는다 (서명은 위조 방지일 뿐 암호화가 아님).
 */
@Component
public class JwtProvider {

    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_STATUS = "status";

    private final JwtProperties properties;
    private final Clock clock;
    private final JWSSigner signer;
    private final JWSVerifier verifier;

    public JwtProvider(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        try {
            this.signer = new MACSigner(properties.secretBytes());
            this.verifier = new MACVerifier(properties.secretBytes());
        } catch (JOSEException e) {
            throw new IllegalStateException("JWT 키 설정이 올바르지 않습니다.", e);
        }
    }

    public String createAccessToken(Member member) {
        Instant now = clock.instant();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(String.valueOf(member.getId()))
                .claim(CLAIM_ROLE, member.getRole().name())
                .claim(CLAIM_STATUS, member.getStatus().name())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(properties.accessTokenTtl())))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        try {
            jwt.sign(signer);
        } catch (JOSEException e) {
            throw new IllegalStateException("JWT 서명에 실패했습니다.", e);
        }
        return jwt.serialize();
    }

    /** Access 토큰 유효시간(초). 프론트가 만료 전에 재발급할 수 있게 응답에 함께 준다 */
    public long accessTokenTtlSeconds() {
        return properties.accessTokenTtl().toSeconds();
    }

    /**
     * 토큰 검증 후 로그인 정보 반환.
     * @throws BusinessException AUTH_002(만료) / AUTH_003(형식·서명·알고리즘이 잘못됨)
     */
    public AuthMember parse(String token) {
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            // 알고리즘을 HS256 으로 고정: 헤더의 alg 를 그대로 믿으면 "alg: none" 같은 위조를 통과시킬 수 있다
            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm()) || !jwt.verify(verifier)) {
                throw new BusinessException(ErrorCode.INVALID_TOKEN);
            }
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            Date expiration = claims.getExpirationTime();
            if (expiration == null || !clock.instant().isBefore(expiration.toInstant())) {
                throw new BusinessException(ErrorCode.EXPIRED_TOKEN);
            }
            return new AuthMember(
                    Long.valueOf(claims.getSubject()),
                    MemberRole.valueOf(claims.getStringClaim(CLAIM_ROLE)),
                    MemberStatus.valueOf(claims.getStringClaim(CLAIM_STATUS))
            );
        } catch (ParseException | JOSEException | IllegalArgumentException | NullPointerException e) {
            // 형식이 깨졌거나, sub/role/status 가 없거나 이상한 값
            throw new BusinessException(ErrorCode.INVALID_TOKEN);
        }
    }
}
