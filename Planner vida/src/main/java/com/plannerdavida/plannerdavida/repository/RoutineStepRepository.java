package com.plannerdavida.plannerdavida.repository;

import com.plannerdavida.plannerdavida.entity.RoutineStep;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RoutineStepRepository extends JpaRepository<RoutineStep, Long> {
    List<RoutineStep> findAllByRoutineIdOrderByStepOrderAsc(Long routineId);
    List<RoutineStep> findAllByRoutineIdInOrderByRoutineIdAscStepOrderAsc(Collection<Long> routineIds);
    Optional<RoutineStep> findByIdAndRoutineId(Long id, Long routineId);
    void deleteAllByRoutineId(Long routineId);
}
