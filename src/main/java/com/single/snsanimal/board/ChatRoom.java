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

    public boolean isStage() {
        return kind == ChatRoomKind.STAGE;
    }

    public ThemeKind themeKind() {
        return theme.getKind();
    }

    /** 머더 미스터리 후기 방인지 (글 · 댓글이 늘 스포, 진실 엔딩을 본 사람에게만 바로 보인다) */
    public boolean isMysteryReview() {
        return !isStage() && themeKind() == ThemeKind.MYSTERY;
    }

    /** 단계 방의 단계 id (단계를 읽지 않는다). 후기 방이면 null */
    public Long getStageId() {
        return stage == null ? null : stage.getId();
    }

    public Long getThemeId() {
        return theme.getId();
    }
}
