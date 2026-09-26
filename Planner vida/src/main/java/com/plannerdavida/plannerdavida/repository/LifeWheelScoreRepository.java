package com.plannerdavida.plannerdavida.repository;

import com.plannerdavida.plannerdavida.entity.LifeWheelScore;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.*;

public interface LifeWheelScoreRepository extends JpaRepository<LifeWheelScore, Long> {
    List<LifeWheelScore> findByUserIdOrderByAreaAsc(Long userId);
}
