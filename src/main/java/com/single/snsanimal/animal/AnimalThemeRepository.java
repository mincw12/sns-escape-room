package com.single.snsanimal.animal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AnimalThemeRepository extends JpaRepository<AnimalTheme, AnimalTheme.Pk> {

    /** 점수 계산용: 24행(8마리 × 3테마)을 동물·테마와 함께 한 번에 */
    @Query("select at from AnimalTheme at join fetch at.animal join fetch at.theme")
    List<AnimalTheme> findAllWithAnimalAndTheme();
}
