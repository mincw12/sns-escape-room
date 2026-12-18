package com.single.snsanimal.puzzle;

import com.single.snsanimal.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 퍼즐 묶음 하나 (V22). 테마 하나에 하나. content = PuzzleContent JSON (정답 포함, 서버만 읽는다) */
@Getter
@Entity
@Table(name = "puzzle_set")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PuzzleSet extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long themeId;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String content;

    /** 공개 전에는 관리자 · 테스트 계정만 */
    @Column(nullable = false)
    private boolean released;

    public static PuzzleSet of(Long themeId, String title, String content, boolean released) {
        PuzzleSet s = new PuzzleSet();
        s.themeId = themeId;
        s.title = title;
        s.content = content;
        s.released = released;
        return s;
    }

    public void replaceContent(String title, String content) {
        this.title = title;
        this.content = content;
    }

    public void setReleased(boolean released) {
        this.released = released;
    }
}
