package com.single.snsanimal.puzzle;

import com.single.snsanimal.global.entity.BaseCreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Arrays;
import java.util.List;

/** 4단계 추측 한 줄 (V22). tokens = 칸마다 문양 키 또는 기호 (공백으로 구분), result = 칸마다 G · Y · X */
@Getter
@Entity
@Table(name = "puzzle_equation_guess")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EquationGuess extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long roundId;

    @Column(nullable = false, length = 200)
    private String tokens;

    @Column(nullable = false, length = 50)
    private String result;

    public static EquationGuess of(Long roundId, List<String> tokens, List<String> result) {
        EquationGuess g = new EquationGuess();
        g.roundId = roundId;
        g.tokens = String.join(" ", tokens);
        g.result = String.join("", result);
        return g;
    }

    public List<String> tokenList() {
        return Arrays.asList(tokens.split(" "));
    }

    public List<String> resultList() {
        return result.chars().mapToObj(c -> String.valueOf((char) c)).toList();
    }
}
