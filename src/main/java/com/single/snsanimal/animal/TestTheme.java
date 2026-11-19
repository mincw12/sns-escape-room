package com.single.snsanimal.animal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 성향 테마 3개 (마스터 데이터) */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TestTheme {

    @Id
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true, length = 20)
    private ThemeCode code;

    @Column(nullable = false, length = 20)
    private String name;

    @Column(nullable = false, length = 20)
    private String positiveLabel;

    @Column(nullable = false, length = 20)
    private String negativeLabel;
}
