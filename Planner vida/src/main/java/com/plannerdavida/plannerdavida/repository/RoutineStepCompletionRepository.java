package com.plannerdavida.plannerdavida.repository;

import com.plannerdavida.plannerdavida.entity.RoutineStepCompletion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RoutineStepCompletionRepository extends JpaRepository<RoutineStepCompletion, Long> {
    List<RoutineStepCompletion> findAllByUserIdAndCompletionDate(Long userId, LocalDate completionDate);
    Optional<RoutineStepCompletion> findByUserIdAndStepIdAndCompletionDate(Long userId, Long stepId, LocalDate completionDate);
    void deleteByUserIdAndStepIdAndCompletionDate(Long userId, Long stepId, LocalDate completionDate);
    void deleteAllByUserIdAndStepIdInAndCompletionDate(Long userId, Collection<Long> stepIds, LocalDate completionDate);
}
