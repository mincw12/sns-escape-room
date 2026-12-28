package com.single.snsanimal.board;

import com.single.snsanimal.escape.EscapeTheme;
import com.single.snsanimal.escape.ThemeKind;
import com.single.snsanimal.global.entity.BaseCreatedEntity;
import com.single.snsanimal.stage.Stage;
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
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 테마의 채팅방 하나 (V24, PLAN.md 6-2). 테마가 늘어나도 글 테이블은 그대로 두고 방 행만 더한다.
 * - STAGE  : 방탈출 단계 방 (stage). 그 단계에 들어간 사람만
 * - REVIEW : 테마 후기 방. 방탈출은 부마다 (partNo), 머더 미스터리 · 퍼즐은 테마에 하나 (partNo = 1)
 * - PLAYING · CUSTOM (V26): 함께 푸는 방, 관리자 방 (ChatRoomKind)
 * 누가 들어가는지 · 무엇을 가리는지는 테마 종류로 정한다 (ChatRoomPolicy)
 */
@Getter
@Entity
@Table(name = "chat_room")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatRoom extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "theme_id", nullable = false, updatable = false)
    private EscapeTheme theme;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private ChatRoomKind kind;

    /** STAGE 방의 단계. 후기 방이면 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stage_id", updatable = false)
    private Stage stage;

    @Column(nullable = false, updatable = false)
    private int partNo;

    /** 관리자 방 이름 (30자). 다른 방은 null — 화면 이름은 종류로 정한다 ('N단계' · '함께 푸는 방' · '후기') */
    @Column(length = NAME_MAX_LENGTH)
    private String name;

    /** 관리자 방의 입장 조건. 다른 방은 null (종류로 정해진다, access()) */
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private ChatRoomAccess access;

    /** 관리자가 숨긴 방: 목록에 없고 들어갈 수 없다 (글은 남는다) */
    @Column(nullable = false)
    private boolean hidden;

    public static final int NAME_MAX_LENGTH = 30;

    private ChatRoom(EscapeTheme theme, ChatRoomKind kind, Stage stage, int partNo) {
        this.theme = theme;
        this.kind = kind;
        this.stage = stage;
        this.partNo = partNo;
    }

    public static ChatRoom stage(EscapeTheme theme, Stage stage) {
        return new ChatRoom(theme, ChatRoomKind.STAGE, stage, stage.getPartNo());
    }

    public static ChatRoom review(EscapeTheme theme, int partNo) {
        return new ChatRoom(theme, ChatRoomKind.REVIEW, null, partNo);
    }

    /** 함께 푸는 방 (머더 미스터리 · 퍼즐, 테마에 하나) */
    public static ChatRoom playing(EscapeTheme theme) {
        return playing(theme, 1);
    }

    /** 함께 푸는 방 — 방탈출 테마의 사건이 붙은 부(V29)마다 하나 */
    public static ChatRoom playing(EscapeTheme theme, int partNo) {
        return new ChatRoom(theme, ChatRoomKind.PLAYING, null, partNo);
    }

    /** 관리자 방 */
    public static ChatRoom custom(EscapeTheme theme, String name, ChatRoomAccess access) {
        ChatRoom room = new ChatRoom(theme, ChatRoomKind.CUSTOM, null, 1);
        room.name = name;
        room.access = access;
        return room;
    }

    /** 관리자 방의 이름 · 입장 조건을 바꾼다 */
    public void rename(String name, ChatRoomAccess access) {
        this.name = name;
        this.access = access;
    }

    public void setHidden(boolean hidden) {
        this.hidden = hidden;
    }

    public boolean isCustom() {
        return kind == ChatRoomKind.CUSTOM;
    }

    /** 입장 조건. 단계 방은 null (그 단계에 들어간 사람), 후기 방 = 끝낸 사람, 함께 푸는 방 = 시작한 사람 */
    public ChatRoomAccess access() {
        return switch (kind) {
            case STAGE -> null;
            case PLAYING -> ChatRoomAccess.STARTED;
            case REVIEW -> ChatRoomAccess.FINISHED;
            case CUSTOM -> access;
        };
    }

    /** 화면에 보이는 방 이름 */
    public String displayName() {
        return switch (kind) {
            case STAGE -> stage.getStageNo() + "단계";
            case PLAYING -> themeKind() == ThemeKind.ESCAPE ? partNo + "부 함께 푸는 방" : "함께 푸는 방";
            case CUSTOM -> name;
            case REVIEW -> themeKind() == ThemeKind.ESCAPE ? partNo + "부 후기" : "후기";
        };
    }

    public boolean isStage() {
        return kind == ChatRoomKind.STAGE;
    }

    public ThemeKind themeKind() {
        return theme.getKind();
    }

    /** 단계 방의 단계 id (단계를 읽지 않는다). 후기 방이면 null */
    public Long getStageId() {
        return stage == null ? null : stage.getId();
    }

    public Long getThemeId() {
        return theme.getId();
    }
}
