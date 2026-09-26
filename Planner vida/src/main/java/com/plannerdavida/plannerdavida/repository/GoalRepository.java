package com.plannerdavida.plannerdavida.repository;

import com.plannerdavida.plannerdavida.entity.Goal;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.*;

public interface GoalRepository extends JpaRepository<Goal, Long> {
    List<Goal> findByUserIdOrderByDueDateAsc(Long userId);
}
