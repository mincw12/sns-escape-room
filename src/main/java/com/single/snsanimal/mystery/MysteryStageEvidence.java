package com.single.snsanimal.mystery;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Objects;

/** 그 추리 단계에서 증거로 인정하는 단서 */
@Getter
@Entity
@Table(name = "mystery_stage_evidence")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MysteryStageEvidence {

    @EmbeddedId
    private Key id;

    public static MysteryStageEvidence of(Long stageId, Long clueId) {
        MysteryStageEvidence e = new MysteryStageEvidence();
        e.id = new Key(stageId, clueId);
        return e;
    }

    public Long getStageId() {
        return id.stageId;
    }

    public Long getClueId() {
        return id.clueId;
    }

    @Embeddable
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    public static class Key implements Serializable {

        @Column(name = "stage_id")
        private Long stageId;

        @Column(name = "clue_id")
        private Long clueId;

        Key(Long stageId, Long clueId) {
            this.stageId = stageId;
            this.clueId = clueId;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(stageId, k.stageId) && Objects.equals(clueId, k.clueId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(stageId, clueId);
        }
    }
}
