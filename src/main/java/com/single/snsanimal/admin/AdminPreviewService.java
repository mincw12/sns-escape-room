package com.single.snsanimal.admin;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.TestAccounts;
import com.single.snsanimal.stage.Stage;
import com.single.snsanimal.stage.StageProgressMover;
import com.single.snsanimal.stage.StageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * 관리자 체험 (/admin/themes → 체험하기). 관리자 본인의 진행은 건드리지 않고, 관리자마다 하나씩 있는 '그림자 계정'으로 방을 푼다.
 * 체험 API(AdminPreviewController)는 기존 방 로직(RoomService · DialogueService · TurtleSoupService · InventoryService)을
 * 그림자 계정 id 로 그대로 부른다 → 대화 단계 · 질문 기록 · 힌트 · 시도 · 탈출 · 보관함이 실제 플레이와 똑같다.
 * 그림자 계정:
 * - 아이디 preview_{관리자 id}, 이메일 preview-{관리자 id}@preview.local, 닉네임 체험·{관리자 id}
 *   ('_' · '·' 은 가입 형식에서 쓸 수 없어서 실제 회원과 겹치지 않는다)
 * - 비밀번호는 아무도 모르는 무작위 값 → 로그인할 수 없다. 메일도 받을 수 없는 도메인 → 비밀번호 찾기도 안 된다
 * - 테스트 계정(TestAccounts)이라 준비 중인 방도 들어간다 (공개 전에 확인하는 용도). 통계 · 회원 목록에서는 뺀다
 */
@Service
@RequiredArgsConstructor
public class AdminPreviewService {

    static final String LOGIN_ID_PREFIX = "preview_";

    private final MemberRepository memberRepository;
    private final StageRepository stageRepository;
    private final StageProgressMover mover;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbc;

    /** 체험 시작: 그림자 계정을 그 방으로 보낸다 (그 방은 처음부터, 앞 방은 탈출, 뒤 방 기록은 지움). 계정이 없으면 만든다 */
    @Transactional
    public Long start(Long adminId, Long stageId) {
        Stage stage = stageRepository.findById(stageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.STAGE_NOT_FOUND));
        Long sandbox = sandboxOrCreate(adminId);
        mover.moveTo(sandbox, stage.getPartNo(), stage.getStageNo());
        return sandbox;
    }

    /** 지금 체험 중인 방을 처음부터 (시도 · 힌트 · 대화 · 질문) */
    @Transactional
    public void reset(Long adminId) {
        mover.resetCurrent(sandbox(adminId));
    }

    /** 퍼즐 체험을 처음부터: 그림자 계정의 그 묶음 진행 · 4단계 기록을 지운다 (외래 키 순서) */
    @Transactional
    public void resetPuzzle(Long adminId, Long setId) {
        Long sandbox = sandboxOrCreate(adminId);
        jdbc.update("""
                DELETE g FROM puzzle_equation_guess g JOIN puzzle_equation_round r ON r.id = g.round_id
                JOIN puzzle_play p ON p.id = r.play_id WHERE p.set_id = ? AND p.member_id = ?""", setId, sandbox);
        jdbc.update("DELETE r FROM puzzle_equation_round r JOIN puzzle_play p ON p.id = r.play_id WHERE p.set_id = ? AND p.member_id = ?",
                setId, sandbox);
        jdbc.update("DELETE FROM puzzle_play WHERE set_id = ? AND member_id = ?", setId, sandbox);
    }

    /** 체험 중인 그림자 계정 id. 아직 체험을 시작하지 않았으면 ADMIN_018 */
    @Transactional(readOnly = true)
    public Long sandbox(Long adminId) {
        Long id = memberRepository.findByLoginId(loginId(adminId)).map(Member::getId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PREVIEW_NOT_STARTED));
        Integer rows = jdbc.queryForObject("SELECT COUNT(*) FROM stage_progress WHERE member_id = ?", Integer.class, id);
        if (rows == null || rows == 0) {
            throw new BusinessException(ErrorCode.PREVIEW_NOT_STARTED);
        }
        return id;
    }

    /**
     * 머더 미스터리 체험용 그림자 계정 (없으면 만든다). 방탈출 체험과 같은 계정을 쓰지만 방 진행은 필요 없다 —
     * 사건의 판은 계정 · 사건마다 따로 있다. 그림자 계정은 테스트 계정이라 공개 전 사건도 된다
     */
    @Transactional
    public Long mysterySandbox(Long adminId) {
        return sandboxOrCreate(adminId);
    }

    private Long sandboxOrCreate(Long adminId) {
        return memberRepository.findByLoginId(loginId(adminId))
                .orElseGet(() -> memberRepository.saveAndFlush(Member.signup(
                        loginId(adminId),
                        "preview-" + adminId + "@" + TestAccounts.PREVIEW_DOMAIN,
                        passwordEncoder.encode(UUID.randomUUID().toString()),
                        "체험·" + adminId)))
                .getId();
    }

    static String loginId(Long adminId) {
        return LOGIN_ID_PREFIX + adminId;
    }
}
