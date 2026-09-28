package com.plannerdavida.plannerdavida.repository;

import com.plannerdavida.plannerdavida.entity.HabitCompletion;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.*;

public interface HabitCompletionRepository extends JpaRepository<HabitCompletion, Long> {

    Optional<HabitCompletion> findByHabitIdAndCompletionDate(Long habitId, LocalDate date);

    @EntityGraph(attributePaths = "habit")
    List<HabitCompletion> findByHabitUserIdAndCompletionDate(Long userId, LocalDate date);

    @EntityGraph(attributePaths = "habit")
    @Query("""
        select hc
        from HabitCompletion hc
        where hc.habit.user.id = :userId
          and hc.completionDate between :start and :end
        order by hc.completionDate
    """)
    List<HabitCompletion> findByUserAndCompletionDateBetween(
            @Param("userId") Long userId,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end
    );

    @Query("""
        select hc.habit.id
        from HabitCompletion hc
        where hc.habit.user.id = :userId
          and hc.completionDate = :date
    """)
    List<Long> findCompletedHabitIdsByUserAndDate(
            @Param("userId") Long userId,
            @Param("date") LocalDate date
    );
}
