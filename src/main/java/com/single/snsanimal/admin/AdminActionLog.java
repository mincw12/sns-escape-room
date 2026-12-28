package com.single.snsanimal.admin;

import com.single.snsanimal.global.entity.BaseCreatedEntity;
import com.single.snsanimal.member.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 관리자 작업 기록 한 줄 (누가 언제 무엇을 누구에게 왜). 쓰기만 하고 고치거나 지우지 않는다 (PLAN.md 4장).
 * 관리자 권한이 털렸을 때 무엇이 바뀌었는지 되짚을 수 있게 한다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminActionLog extends BaseCreatedEntity {

    public enum Action {
        SANCTION, LIFT_SANCTION, FORCE_WITHDRAW, DELETE_POST, DELETE_COMMENT,
        // 방 콘텐츠 (정답·진상 값은 기록에도 남기지 않는다 — 기록을 보는 사람에게 정답이 드러나지 않게)
        UPDATE_STAGE_CONTENT, ADD_STAGE_ANSWER, UPDATE_TURTLE_SOUP, UPDATE_DIALOGUE, UPDATE_STAGE_IMAGES, UPDATE_STAGE_REWARD, UPDATE_ANSWER_BLANKS, UPDATE_STAGE_WORDS, UPDATE_INSCRIPTION, PUBLISH_STAGE, PREPARE_STAGE,
        UPDATE_THEME, UPDATE_THEME_PART, CREATE_THEME,
        // 머더 미스터리 사건 (내용 값은 남기지 않고 개수만)
        UPDATE_MYSTERY_CONTENT, RELEASE_MYSTERY, UPDATE_PUZZLE_CONTENT, RELEASE_PUZZLE,
        // 채팅방 (V26, 관리자 방 만들기 · 바꾸기 · 숨기기 · 지우기)
        CREATE_CHAT_ROOM, UPDATE_CHAT_ROOM, DELETE_CHAT_ROOM,
        // 콘텐츠 관리 (V27: 넣기 · 되돌리기 · 내려받기, 내용 값은 남기지 않는다)
        UPDATE_CONTENT, RESTORE_CONTENT, EXPORT_CONTENT, UPDATE_THEME_COVER,
        // 사건 그림 (V30: 올리기 · 지우기)
        UPDATE_MYSTERY_IMAGES,
        DELETE_WITHDRAWN
    }

    public enum TargetType { MEMBER, SANCTION, POST, COMMENT, STAGE, WITHDRAWN_MEMBER, THEME, MYSTERY_CASE, PUZZLE_SET, CHAT_ROOM }

    public static final int DETAIL_MAX_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admin_id", nullable = false, updatable = false)
    private Member admin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private Action action;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private TargetType targetType;

    @Column(nullable = false, updatable = false)
    private Long targetId;

    @Column(length = DETAIL_MAX_LENGTH, updatable = false)
    private String detail;

    private AdminActionLog(Member admin, Action action, TargetType targetType, Long targetId, String detail) {
        this.admin = admin;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.detail = detail == null || detail.length() <= DETAIL_MAX_LENGTH ? detail : detail.substring(0, DETAIL_MAX_LENGTH);
    }

    public static AdminActionLog of(Member admin, Action action, TargetType targetType, Long targetId, String detail) {
        return new AdminActionLog(admin, action, targetType, targetId, detail);
    }
}
