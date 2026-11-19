package com.single.snsanimal.member;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.dto.SignupRequest;
import com.single.snsanimal.member.dto.SignupResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;

    public boolean isEmailAvailable(String email) {
        return !memberRepository.existsByEmail(normalizeEmail(email));
    }

    public boolean isNicknameAvailable(String nickname) {
        return !memberRepository.existsByNickname(nickname);
    }

    @Transactional
    public SignupResponse signup(SignupRequest request) {
        String email = normalizeEmail(request.getEmail());
        String nickname = request.getNickname();

        if (!request.getPassword().equals(request.getPasswordConfirm())) {
            throw new BusinessException(ErrorCode.PASSWORD_CONFIRM_MISMATCH);
        }
        // 1차 방어: 미리 조회해서 친절한 에러 메시지
        if (memberRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        if (memberRepository.existsByNickname(nickname)) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }

        Member member = Member.signup(email, passwordEncoder.encode(request.getPassword()), nickname);
        try {
            // 2차 방어: 조회와 저장 사이에 같은 값으로 동시에 가입하면 DB UNIQUE 제약이 막음.
            // saveAndFlush 로 INSERT 를 즉시 실행해야 여기서 예외를 잡을 수 있음 (save 만 하면 커밋 시점에 터짐)
            memberRepository.saveAndFlush(member);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(resolveDuplicateError(e));
        }

        return new SignupResponse(member.getId(), member.getNickname(), member.getStatus());
    }

    /** 대소문자·앞뒤 공백만 다른 이메일로 중복 가입하는 것을 막기 위해 소문자로 통일 */
    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /** 어떤 UNIQUE 제약(V1__create_member.sql 의 제약 이름)에 걸렸는지로 에러 코드 결정 */
    private ErrorCode resolveDuplicateError(DataIntegrityViolationException e) {
        String message = String.valueOf(e.getMostSpecificCause().getMessage());
        if (message.contains("uk_member_nickname")) {
            return ErrorCode.DUPLICATE_NICKNAME;
        }
        return ErrorCode.DUPLICATE_EMAIL;
    }
}
