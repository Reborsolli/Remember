package com.plannerdavida.plannerdavida.repository;

import com.plannerdavida.plannerdavida.entity.HabitCompletion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.*;

public interface HabitCompletionRepository extends JpaRepository<HabitCompletion, Long> {
    Optional<HabitCompletion> findByHabitIdAndCompletionDate(Long habitId, LocalDate date);
List<HabitCompletion> findByHabitUserIdAndCompletionDate(Long userId, LocalDate date);
    List<HabitCompletion> findByHabitUserIdAndCompletionDateBetween(Long userId, LocalDate start, LocalDate end);
}
