package com.plannerdavida.plannerdavida.repository;

import com.plannerdavida.plannerdavida.entity.Habit;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.*;

public interface HabitRepository extends JpaRepository<Habit, Long> {
    List<Habit> findAllByOrderByIdAsc();

    List<Habit> findByActiveTrueOrderByIdAsc();

    List<Habit> findByUserIdAndActiveTrueOrderByIdAsc(Long userId);
}
