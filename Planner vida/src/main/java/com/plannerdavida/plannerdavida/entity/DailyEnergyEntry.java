package com.plannerdavida.plannerdavida.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.Instant;
import java.util.Objects;

@Entity
@IdClass(DailyEnergyEntry.DailyEnergyId.class)
@Table(name = "daily_energy_entries")
public class DailyEnergyEntry {
    @Id
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Id
    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(name = "energy_level", nullable = false, length = 16)
    private String energyLevel;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public LocalDate getEntryDate() { return entryDate; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }
    public String getEnergyLevel() { return energyLevel; }
    public void setEnergyLevel(String energyLevel) { this.energyLevel = energyLevel; }
    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }

    public static class DailyEnergyId implements Serializable {
        private Long userId;
        private LocalDate entryDate;

        public DailyEnergyId() {}

        public DailyEnergyId(Long userId, LocalDate entryDate) {
            this.userId = userId;
            this.entryDate = entryDate;
        }

        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public LocalDate getEntryDate() { return entryDate; }
        public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof DailyEnergyId that)) return false;
            return Objects.equals(userId, that.userId) && Objects.equals(entryDate, that.entryDate);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, entryDate);
        }
    }
}
