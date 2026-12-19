package com.plannerdavida.plannerdavida.repository;

import com.plannerdavida.plannerdavida.entity.DailyEnergyEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface DailyEnergyEntryRepository extends JpaRepository<DailyEnergyEntry, DailyEnergyEntry.DailyEnergyId> {
    List<DailyEnergyEntry> findAllByUserIdAndEntryDateBetweenOrderByEntryDateAsc(
            Long userId,
            LocalDate from,
            LocalDate to
    );
}
