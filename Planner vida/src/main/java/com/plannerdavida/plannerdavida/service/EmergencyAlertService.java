package com.plannerdavida.plannerdavida.service;

import com.plannerdavida.plannerdavida.entity.EmergencyAlertLog;
import com.plannerdavida.plannerdavida.entity.EmergencyContactSettings;
import com.plannerdavida.plannerdavida.entity.Medication;
import com.plannerdavida.plannerdavida.entity.PlannerEvent;
import com.plannerdavida.plannerdavida.entity.User;
import com.plannerdavida.plannerdavida.repository.EmergencyAlertLogRepository;
import com.plannerdavida.plannerdavida.repository.EmergencyContactSettingsRepository;
import com.plannerdavida.plannerdavida.repository.MedicationRepository;
import com.plannerdavida.plannerdavida.repository.MedicationTakenRepository;
import com.plannerdavida.plannerdavida.repository.PlannerEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class EmergencyAlertService {
    private static final Logger logger = LoggerFactory.getLogger(EmergencyAlertService.class);
    private static final String MEDICATION_ALERT = "Uma dose programada ainda não foi confirmada.";
    private static final String EVENT_CREATED_ALERT = "Um compromisso importante foi adicionado.";
    private static final String EVENT_REMINDER_ALERT = "Há um compromisso importante se aproximando.";

    private final EmergencyContactSettingsRepository contacts;
    private final EmergencyAlertLogRepository alertLogs;
    private final MedicationRepository medications;
    private final MedicationTakenRepository medicationTaken;
    private final PlannerEventRepository events;
    private final WhatsAppCloudApiService whatsapp;
    private final EmailService email;
    private final Clock clock;

    public EmergencyAlertService(
            EmergencyContactSettingsRepository contacts,
            EmergencyAlertLogRepository alertLogs,
            MedicationRepository medications,
            MedicationTakenRepository medicationTaken,
            PlannerEventRepository events,
            WhatsAppCloudApiService whatsapp,
            EmailService email,
            Clock clock
    ) {
        this.contacts = contacts;
        this.alertLogs = alertLogs;
        this.medications = medications;
        this.medicationTaken = medicationTaken;
        this.events = events;
        this.whatsapp = whatsapp;
        this.email = email;
        this.clock = clock;
    }

    public ManualAlertResult sendManualSos(User user) {
        Long userId = user.getId();
        String alertKey = "manual-sos:" + UUID.randomUUID();
        EmergencyContactSettings contact = contacts.findByUserId(userId).orElse(null);
        if (contact == null) {
            EmergencyAlertLog failure = recordManualFailure(userId, alertKey, "Emergency contact is not configured");
            return manualResult(List.of(failure));
        }
        if (!contact.isEnabled() || !contact.isConsent()) {
            EmergencyAlertLog failure = recordManualFailure(userId, alertKey, "Emergency contact alerts are disabled or not authorized");
            return manualResult(List.of(failure));
        }

        List<EmergencyAlertLog> deliveries = new ArrayList<>();
        String message = "Uma pessoa pediu ajuda. Entre em contato assim que possível.";
        if (contact.isNotifyWhatsapp() && whatsapp.isConfigured() && !contact.getPhoneE164().isBlank()) {
            deliveries.add(sendChannel(contact, alertKey, "whatsapp", "manual_sos", message, user.getName()));
        }
        if (contact.isNotifyEmail() && email.isEnabled() && !contact.getEmailAddress().isBlank()) {
            deliveries.add(sendChannel(contact, alertKey, "email", "manual_sos", message, user.getName()));
        }
        if (deliveries.isEmpty()) {
            deliveries.add(recordManualFailure(userId, alertKey, "No configured delivery channel is available"));
        }
        return manualResult(deliveries);
    }

    public List<EmergencyAlertLog> recentDeliveries(Long userId) {
        return alertLogs.findTop20ByUserIdOrderBySentAtDesc(userId);
    }

    public void urgentEventCreated(PlannerEvent event) {
        if (event.getId() == null || event.getUser() == null || event.getUser().getId() == null) return;
        contacts.findByUserId(event.getUser().getId()).ifPresent(contact -> {
            if (contact.isNotifyUrgentEvents()) {
                sendOnce(
                        contact,
                        "event-created:" + event.getId(),
                        EVENT_CREATED_ALERT,
                        "urgent event created"
                );
            }
        });
    }

    @Scheduled(fixedDelayString = "${app.whatsapp.alert-scan-interval-ms:60000}")
    public void scanScheduledAlerts() {
        if (!whatsapp.isConfigured() && !email.isEnabled()) return;

        for (EmergencyContactSettings contact : contacts.findByEnabledTrueAndConsentTrue()) {
            ZoneId zone;
            try {
                zone = ZoneId.of(contact.getTimeZone());
            } catch (DateTimeException error) {
                logger.error("Skipping emergency alerts for user {} due to invalid time zone", contact.getUserId(), error);
                continue;
            }

            LocalDateTime now = LocalDateTime.now(clock.withZone(zone));
            checkLateMedications(contact, now);
            checkUrgentEvents(contact, now);
        }
    }

    private void checkLateMedications(EmergencyContactSettings contact, LocalDateTime now) {
        if (!contact.isNotifyMedicationLate()) return;
        Long userId = contact.getUserId();
        LocalDate today = now.toLocalDate();

        for (Medication medication : medications.findByUserIdAndActiveTrueOrderByTimeAsc(userId)) {
            if (medication.getTime() == null
                    || (medication.getStartDate() != null && today.isBefore(medication.getStartDate()))
                    || (medication.getEndDate() != null && today.isAfter(medication.getEndDate()))
                    || medicationTaken.findByMedicationIdAndTakenDateAndMedicationUserId(
                            medication.getId(), today, userId
                    ).isPresent()) {
                continue;
            }

            LocalDateTime lateAt = today.atTime(medication.getTime())
                    .plusMinutes(contact.getMedicationLateMinutes());
            if (!now.isBefore(lateAt)) {
                sendOnce(
                        contact,
                        "medication-late:" + medication.getId() + ":" + today,
                        MEDICATION_ALERT,
                        "medication late"
                );
            }
        }
    }

    private void checkUrgentEvents(EmergencyContactSettings contact, LocalDateTime now) {
        if (!contact.isNotifyUrgentEvents()) return;
        LocalDate today = now.toLocalDate();
        for (int dayOffset = 0; dayOffset <= 1; dayOffset++) {
            LocalDate eventDate = today.plusDays(dayOffset);
            for (PlannerEvent event : events.findByUserIdAndEventDateAndUrgency(
                    contact.getUserId(), eventDate, "no-delay"
            )) {
                if (event.isCompleted() || event.getStartTime() == null) continue;

                LocalDateTime startsAt = eventDate.atTime(event.getStartTime());
                LocalDateTime reminderAt = startsAt.minusMinutes(contact.getUrgentReminderMinutes());
                if (!now.isBefore(reminderAt)
                        && now.isBefore(reminderAt.plusMinutes(2))
                        && now.isBefore(startsAt)) {
                    sendOnce(
                            contact,
                            "event-reminder:" + event.getId() + ":" + eventDate + ":" + event.getStartTime(),
                            EVENT_REMINDER_ALERT,
                            "urgent event reminder"
                    );
                }
            }
        }
    }

    private void sendOnce(
            EmergencyContactSettings contact,
            String alertKey,
            String message,
            String alertType
    ) {
        if (!contact.isEnabled() || !contact.isConsent()) return;
        boolean delivered = false;
        if (contact.isNotifyWhatsapp() && whatsapp.isConfigured() && !contact.getPhoneE164().isBlank()) {
            sendChannel(contact, alertKey, "whatsapp", alertType, message, "A pessoa acompanhada");
            delivered = true;
        }
        if (contact.isNotifyEmail() && email.isEnabled() && !contact.getEmailAddress().isBlank()) {
            sendChannel(contact, alertKey, "email", alertType, message, "A pessoa acompanhada");
            delivered = true;
        }
        if (!delivered) {
            recordAutomaticFailure(contact, alertKey, alertType);
        }
    }

    private void recordAutomaticFailure(
            EmergencyContactSettings contact,
            String alertKey,
            String alertType
    ) {
        if (alertLogs.findByUserIdAndAlertKeyAndChannel(contact.getUserId(), alertKey, "none").isPresent()) return;
        EmergencyAlertLog log = new EmergencyAlertLog();
        log.setUserId(contact.getUserId());
        log.setAlertKey(alertKey);
        log.setChannel("none");
        log.setAlertType(alertType);
        log.setStatus("failed");
        log.setErrorMessage("No selected delivery channel is configured");
        log.setSentAt(clock.instant());
        alertLogs.save(log);
    }

    private EmergencyAlertLog sendChannel(
            EmergencyContactSettings contact,
            String alertKey,
            String channel,
            String alertType,
            String message,
            String accountName
    ) {
        Optional<EmergencyAlertLog> previous = alertLogs.findByUserIdAndAlertKeyAndChannel(
                contact.getUserId(), alertKey, channel
        );
        EmergencyAlertLog log = previous.orElseGet(EmergencyAlertLog::new);
        if (previous.isPresent() && ("sent".equals(log.getStatus()) || "pending".equals(log.getStatus()))) return log;

        log.setUserId(contact.getUserId());
        log.setAlertKey(alertKey);
        log.setChannel(channel);
        log.setAlertType(alertType);
        log.setStatus("pending");
        log.setErrorMessage(null);
        log.setSentAt(clock.instant());
        log = alertLogs.save(log);

        try {
            if ("whatsapp".equals(channel)) {
                whatsapp.sendGenericTemplate(contact.getPhoneE164(), message);
            } else {
                boolean manualHelp = "manual_sos".equals(alertType);
                String emailSubject = manualHelp
                        ? "Pedido de ajuda — Planner de Vida"
                        : "Aviso importante — Planner de Vida";
                String emailBody = manualHelp
                        ? (accountName == null || accountName.isBlank() ? "Uma pessoa próxima" : accountName.trim())
                                + " pediu ajuda pelo Planner de Vida. Entre em contato assim que possível."
                        : message;
                if (!email.sendEmergencyAlert(contact.getEmailAddress(), emailSubject, emailBody)) {
                    return markFailed(log, "Email delivery failed or is unavailable");
                }
            }
            log.setStatus("sent");
        } catch (IOException error) {
            logger.error("Could not send {} {} alert for user {}", alertType, channel, contact.getUserId(), error);
            return markFailed(log, "Delivery failed through " + channel);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            logger.error("Interrupted while sending {} {} alert for user {}", alertType, channel, contact.getUserId(), error);
            return markFailed(log, "Delivery was interrupted");
        }
        return alertLogs.save(log);
    }

    private EmergencyAlertLog markFailed(EmergencyAlertLog log, String message) {
        log.setStatus("failed");
        log.setErrorMessage(message);
        return alertLogs.save(log);
    }

    private EmergencyAlertLog recordManualFailure(Long userId, String alertKey, String message) {
        EmergencyAlertLog log = new EmergencyAlertLog();
        log.setUserId(userId);
        log.setAlertKey(alertKey);
        log.setChannel("none");
        log.setAlertType("manual_sos");
        log.setStatus("failed");
        log.setErrorMessage(message);
        log.setSentAt(clock.instant());
        return alertLogs.save(log);
    }

    private static ManualAlertResult manualResult(List<EmergencyAlertLog> logs) {
        List<AlertDelivery> deliveries = logs.stream()
                .map(log -> new AlertDelivery(
                        log.getChannel(),
                        log.getAlertType(),
                        log.getStatus(),
                        log.getSentAt(),
                        log.getErrorMessage()
                ))
                .toList();
        boolean accepted = deliveries.stream().anyMatch(delivery -> "sent".equals(delivery.status()));
        long failedCount = deliveries.stream().filter(delivery -> "failed".equals(delivery.status())).count();
        String message = accepted && failedCount > 0
                ? "O pedido foi enviado por um canal, mas outro falhou. Confira o histórico."
                : accepted
                    ? "Pedido de ajuda enviado."
                    : "Não foi possível enviar o pedido de ajuda. Confira o contato e os canais configurados.";
        return new ManualAlertResult(accepted, message, deliveries);
    }

    public record AlertDelivery(String channel, String alertType, String status, java.time.Instant sentAt, String errorMessage) {}
    public record ManualAlertResult(boolean accepted, String message, List<AlertDelivery> alerts) {}
}
