package com.plannerdavida.plannerdavida.repository;

import com.plannerdavida.plannerdavida.entity.MedicationTaken;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.*;

public interface MedicationTakenRepository extends JpaRepository<MedicationTaken, Long> {
    Optional<MedicationTaken> findByMedicationIdAndTakenDate(Long medicationId, LocalDate date);
List<MedicationTaken> findByMedicationUserIdAndTakenDate(Long userId, LocalDate date);
}
