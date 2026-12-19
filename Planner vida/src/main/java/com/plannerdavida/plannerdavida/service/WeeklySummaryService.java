package com.plannerdavida.plannerdavida.service;

import com.plannerdavida.plannerdavida.entity.DailyEnergyEntry;
import com.plannerdavida.plannerdavida.entity.Habit;
import com.plannerdavida.plannerdavida.entity.HabitCompletion;
import com.plannerdavida.plannerdavida.entity.Medication;
import com.plannerdavida.plannerdavida.entity.MedicationTaken;
import com.plannerdavida.plannerdavida.entity.MoodEntry;
import com.plannerdavida.plannerdavida.entity.PlannerEvent;
import com.plannerdavida.plannerdavida.repository.DailyEnergyEntryRepository;
import com.plannerdavida.plannerdavida.repository.EmergencyContactSettingsRepository;
import com.plannerdavida.plannerdavida.repository.HabitCompletionRepository;
import com.plannerdavida.plannerdavida.repository.HabitRepository;
import com.plannerdavida.plannerdavida.repository.MedicationRepository;
import com.plannerdavida.plannerdavida.repository.MedicationTakenRepository;
import com.plannerdavida.plannerdavida.repository.MoodEntryRepository;
import com.plannerdavida.plannerdavida.repository.PlannerEventRepository;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class WeeklySummaryService {
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("America/Sao_Paulo");
    private static final Logger logger = LoggerFactory.getLogger(WeeklySummaryService.class);

    private final MoodEntryRepository moods;
    private final DailyEnergyEntryRepository energy;
    private final MedicationRepository medications;
    private final MedicationTakenRepository medicationTaken;
    private final HabitRepository habits;
    private final HabitCompletionRepository habitCompletions;
    private final PlannerEventRepository events;
    private final EmergencyContactSettingsRepository contacts;
    private final Clock clock;

    public WeeklySummaryService(
            MoodEntryRepository moods,
            DailyEnergyEntryRepository energy,
            MedicationRepository medications,
            MedicationTakenRepository medicationTaken,
            HabitRepository habits,
            HabitCompletionRepository habitCompletions,
            PlannerEventRepository events,
            EmergencyContactSettingsRepository contacts,
            Clock clock
    ) {
        this.moods = moods;
        this.energy = energy;
        this.medications = medications;
        this.medicationTaken = medicationTaken;
        this.habits = habits;
        this.habitCompletions = habitCompletions;
        this.events = events;
        this.contacts = contacts;
        this.clock = clock;
    }

    @Transactional
    public WeeklySummary latest(Long userId) {
        LocalDate to = LocalDate.now(clock.withZone(zoneFor(userId)));
        return summarize(userId, to.minusDays(6), to);
    }

    @Transactional
    public WeeklySummary summarize(Long userId, LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from)
                || ChronoUnit.DAYS.between(from, to) != 6
                || to.isAfter(LocalDate.now(clock.withZone(zoneFor(userId))))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a complete seven-day period ending no later than today");
        }

        ZoneId zone = zoneFor(userId);
        Instant fromInstant = from.atStartOfDay(zone).toInstant();
        Instant toExclusive = to.plusDays(1).atStartOfDay(zone).toInstant();
        List<MoodSummary> moodEntries = moods.findByUserIdOrderByRecordedAtDesc(userId).stream()
                .filter(entry -> !entry.getRecordedAt().isBefore(fromInstant) && entry.getRecordedAt().isBefore(toExclusive))
                .map(entry -> new MoodSummary(entry.getId(), entry.getMood(), entry.getRecordedAt()))
                .sorted((left, right) -> left.recordedAt().compareTo(right.recordedAt()))
                .toList();

        List<EnergySummary> energyEntries = energy.findAllByUserIdAndEntryDateBetweenOrderByEntryDateAsc(userId, from, to).stream()
                .map(entry -> new EnergySummary(entry.getEntryDate(), entry.getEnergyLevel(), entry.getRecordedAt()))
                .toList();

        MedicationSummary medicationSummary = medicationSummary(userId, from, to);
        List<HabitSummary> habitSummaries = habitSummaries(userId, from, to);
        List<EventSummary> eventSummaries = events.findByUserIdAndEventDateBetweenOrderByEventDateAscStartTimeAsc(userId, from, to).stream()
                .map(WeeklySummaryService::toEventSummary)
                .toList();

        return new WeeklySummary(from, to, clock.instant(), moodEntries, energyEntries, medicationSummary, habitSummaries, eventSummaries);
    }

    private MedicationSummary medicationSummary(Long userId, LocalDate from, LocalDate to) {
        List<Medication> activeMedications = medications.findByUserIdAndActiveTrueOrderByTimeAsc(userId);
        List<MedicationTaken> marks = medicationTaken.findByMedicationUserIdAndTakenDateBetween(userId, from, to);
        Set<MedicationDate> takenOn = new HashSet<>();
        for (MedicationTaken mark : marks) {
            takenOn.add(new MedicationDate(mark.getMedication().getId(), mark.getTakenDate()));
        }

        List<MedicationEntry> entries = new ArrayList<>();
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            for (Medication medication : activeMedications) {
                if ((medication.getStartDate() != null && date.isBefore(medication.getStartDate()))
                        || (medication.getEndDate() != null && date.isAfter(medication.getEndDate()))) {
                    continue;
                }
                entries.add(new MedicationEntry(
                        medication.getId(),
                        medication.getName(),
                        medication.getDosage(),
                        medication.getQuantity(),
                        medication.getTime(),
                        date,
                        takenOn.contains(new MedicationDate(medication.getId(), date))
                ));
            }
        }
        return new MedicationSummary(from, to, entries);
    }

    private List<HabitSummary> habitSummaries(Long userId, LocalDate from, LocalDate to) {
        Map<Long, HabitSummaryBuilder> summaries = new HashMap<>();
        for (Habit habit : habits.findByUserIdAndActiveTrueOrderByIdAsc(userId)) {
            summaries.put(habit.getId(), new HabitSummaryBuilder(habit.getId(), habit.getName()));
        }
        List<HabitCompletion> completions = habitCompletions.findByCompletionDateBetween(from, to, userId);
        for (HabitCompletion completion : completions) {
            Habit habit = completion.getHabit();
            HabitSummaryBuilder summary = summaries.computeIfAbsent(
                    habit.getId(),
                    ignored -> new HabitSummaryBuilder(habit.getId(), habit.getName())
            );
            summary.completionDates.add(completion.getCompletionDate());
        }
        return summaries.values().stream()
                .map(HabitSummaryBuilder::toResponse)
                .sorted((left, right) -> left.name().compareToIgnoreCase(right.name()))
                .toList();
    }

    private ZoneId zoneFor(Long userId) {
        String zone = contacts.findByUserId(userId)
                .map(contact -> contact.getTimeZone())
                .filter(value -> value != null && !value.isBlank())
                .orElse(DEFAULT_ZONE.getId());
        try {
            return ZoneId.of(zone);
        } catch (DateTimeException error) {
            logger.error("Invalid time zone in emergency contact settings for user {}; using {}", userId, DEFAULT_ZONE, error);
            return DEFAULT_ZONE;
        }
    }

    private static EventSummary toEventSummary(PlannerEvent event) {
        return new EventSummary(
                event.getId(),
                event.getTitle(),
                event.getDescription(),
                event.getEventDate(),
                event.getStartTime(),
                event.getEndTime(),
                event.getIcon(),
                event.getUrgency(),
                event.isCompleted()
        );
    }

    private record MedicationDate(Long medicationId, LocalDate date) {}

    private static class HabitSummaryBuilder {
        private final Long id;
        private final String name;
        private final Set<LocalDate> completionDates = new HashSet<>();

        private HabitSummaryBuilder(Long id, String name) {
            this.id = id;
            this.name = name;
        }

        private HabitSummary toResponse() {
            return new HabitSummary(id, name, completionDates.stream().sorted().toList());
        }
    }

    public record WeeklySummary(
            LocalDate from,
            LocalDate to,
            Instant generatedAt,
            List<MoodSummary> moods,
            List<EnergySummary> energy,
            MedicationSummary medications,
            List<HabitSummary> habits,
            List<EventSummary> events
    ) {}
    public record MoodSummary(Long id, String mood, Instant recordedAt) {}
    public record EnergySummary(LocalDate date, String energyLevel, Instant recordedAt) {}
    public record MedicationSummary(LocalDate from, LocalDate to, List<MedicationEntry> entries) {}
    public record MedicationEntry(
            Long medicationId,
            String name,
            String dosage,
            String quantity,
            LocalTime time,
            LocalDate date,
            boolean taken
    ) {}
    public record HabitSummary(Long id, String name, List<LocalDate> completionDates) {}
    public record EventSummary(
            Long id,
            String title,
            String description,
            LocalDate eventDate,
            LocalTime startTime,
            LocalTime endTime,
            String icon,
            String urgency,
            boolean completed
    ) {}
}
