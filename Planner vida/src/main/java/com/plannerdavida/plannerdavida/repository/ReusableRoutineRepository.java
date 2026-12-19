package com.plannerdavida.plannerdavida.repository;

import com.plannerdavida.plannerdavida.entity.ReusableRoutine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReusableRoutineRepository extends JpaRepository<ReusableRoutine, Long> {
    List<ReusableRoutine> findAllByUserIdOrderBySortOrderAscIdAsc(Long userId);
    Optional<ReusableRoutine> findByIdAndUserId(Long id, Long userId);
    long countByUserId(Long userId);
}
