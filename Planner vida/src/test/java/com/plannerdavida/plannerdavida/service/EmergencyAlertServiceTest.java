package com.plannerdavida.plannerdavida.service;

import com.plannerdavida.plannerdavida.entity.EmergencyContactSettings;
import com.plannerdavida.plannerdavida.entity.EmergencyAlertLog;
import com.plannerdavida.plannerdavida.entity.Medication;
import com.plannerdavida.plannerdavida.entity.PlannerEvent;
import com.plannerdavida.plannerdavida.entity.User;
import com.plannerdavida.plannerdavida.repository.EmergencyAlertLogRepository;
import com.plannerdavida.plannerdavida.repository.EmergencyContactSettingsRepository;
import com.plannerdavida.plannerdavida.repository.MedicationRepository;
import com.plannerdavida.plannerdavida.repository.MedicationTakenRepository;
import com.plannerdavida.plannerdavida.repository.PlannerEventRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EmergencyAlertServiceTest {
    private final EmergencyContactSettingsRepository contacts = mock(EmergencyContactSettingsRepository.class);
    private final EmergencyAlertLogRepository logs = mock(EmergencyAlertLogRepository.class);
    private final MedicationRepository medications = mock(MedicationRepository.class);
    private final MedicationTakenRepository taken = mock(MedicationTakenRepository.class);
    private final PlannerEventRepository events = mock(PlannerEventRepository.class);
    private final WhatsAppCloudApiService whatsapp = mock(WhatsAppCloudApiService.class);
    private final EmailService email = mock(EmailService.class);

    @Test
    void doesNotScanOrSendWhenWhatsAppIsNotConfigured() throws Exception {
        when(whatsapp.isConfigured()).thenReturn(false);
        EmergencyAlertService service = createService("2026-03-05T08:31:00Z");

        service.scanScheduledAlerts();

        verifyNoInteractions(contacts, logs, medications, taken, events);
        verify(whatsapp, never()).sendGenericTemplate(any(), any());
    }

    @Test
    void sendsOneGenericAlertForAnUnconfirmedLateDose() throws Exception {
        when(whatsapp.isConfigured()).thenReturn(true);
        EmergencyContactSettings contact = enabledContact();
        when(contacts.findByEnabledTrueAndConsentTrue()).thenReturn(List.of(contact));

        Medication medication = mock(Medication.class);
        when(medication.getId()).thenReturn(17L);
        when(medication.getTime()).thenReturn(LocalTime.of(8, 0));
        when(medications.findByUserIdAndActiveTrueOrderByTimeAsc(9L)).thenReturn(List.of(medication));
        when(taken.findByMedicationIdAndTakenDateAndMedicationUserId(
                17L, LocalDate.of(2026, 3, 5), 9L
        )).thenReturn(Optional.empty());
        when(events.findByUserIdAndEventDateAndUrgency(9L, LocalDate.of(2026, 3, 5), "no-delay"))
                .thenReturn(List.of());
        when(logs.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        createService("2026-03-05T08:31:00Z").scanScheduledAlerts();

        verify(whatsapp).sendGenericTemplate(
                "+5511999999999",
                "Uma dose programada ainda não foi confirmada."
        );
        verify(logs, times(2)).save(any());
    }

    @Test
    void sendsGenericReminderWithinTheConfiguredWindowBeforeAnUrgentEvent() throws Exception {
        when(whatsapp.isConfigured()).thenReturn(true);
        EmergencyContactSettings contact = enabledContact();
        when(contacts.findByEnabledTrueAndConsentTrue()).thenReturn(List.of(contact));
        when(medications.findByUserIdAndActiveTrueOrderByTimeAsc(9L)).thenReturn(List.of());

        PlannerEvent event = mock(PlannerEvent.class);
        when(event.getId()).thenReturn(22L);
        when(event.getStartTime()).thenReturn(LocalTime.of(9, 30));
        when(events.findByUserIdAndEventDateAndUrgency(9L, LocalDate.of(2026, 3, 5), "no-delay"))
                .thenReturn(List.of(event));
        when(logs.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        createService("2026-03-05T08:31:00Z").scanScheduledAlerts();

        verify(whatsapp).sendGenericTemplate(
                "+5511999999999",
                "Há um compromisso importante se aproximando."
        );
    }

    @Test
    void sendsReminderForAnUrgentEventTomorrowWhenItsReminderWindowStartsToday() throws Exception {
        when(whatsapp.isConfigured()).thenReturn(true);
        EmergencyContactSettings contact = enabledContact();
        when(contacts.findByEnabledTrueAndConsentTrue()).thenReturn(List.of(contact));
        when(medications.findByUserIdAndActiveTrueOrderByTimeAsc(9L)).thenReturn(List.of());
        when(events.findByUserIdAndEventDateAndUrgency(9L, LocalDate.of(2026, 3, 5), "no-delay"))
                .thenReturn(List.of());
        contact.setUrgentReminderMinutes(1440);

        PlannerEvent event = mock(PlannerEvent.class);
        when(event.getId()).thenReturn(23L);
        when(event.getStartTime()).thenReturn(LocalTime.of(23, 31));
        when(events.findByUserIdAndEventDateAndUrgency(9L, LocalDate.of(2026, 3, 6), "no-delay"))
                .thenReturn(List.of(event));
        when(logs.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        createService("2026-03-05T23:31:00Z").scanScheduledAlerts();

        verify(whatsapp).sendGenericTemplate(
                "+5511999999999",
                "Há um compromisso importante se aproximando."
        );
    }

    @Test
    void sendsGenericAlertWhenAnUrgentEventIsCreated() throws Exception {
        when(whatsapp.isConfigured()).thenReturn(true);
        EmergencyContactSettings contact = enabledContact();
        when(contacts.findByUserId(9L)).thenReturn(Optional.of(contact));
        when(logs.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        User user = mock(User.class);
        when(user.getId()).thenReturn(9L);
        PlannerEvent event = mock(PlannerEvent.class);
        when(event.getId()).thenReturn(22L);
        when(event.getUser()).thenReturn(user);

        createService("2026-03-05T08:31:00Z").urgentEventCreated(event);

        verify(whatsapp).sendGenericTemplate(
                "+5511999999999",
                "Um compromisso importante foi adicionado."
        );
    }

    @Test
    void sendsManualHelpOnEveryConfiguredChannelAndRecordsStatus() throws Exception {
        User user = mock(User.class);
        when(user.getId()).thenReturn(12L);
        when(user.getName()).thenReturn("Ana");
        EmergencyContactSettings contact = enabledContact();
        contact.setUserId(12L);
        contact.setEmailAddress("trusted@example.com");
        contact.setNotifyEmail(true);
        when(contacts.findByUserId(12L)).thenReturn(Optional.of(contact));
        when(whatsapp.isConfigured()).thenReturn(true);
        when(email.isEnabled()).thenReturn(true);
        when(email.sendEmergencyAlert(eq("trusted@example.com"), eq("Pedido de ajuda — Planner de Vida"), anyString()))
                .thenReturn(true);
        when(logs.findByUserIdAndAlertKeyAndChannel(eq(12L), anyString(), anyString())).thenReturn(Optional.empty());
        when(logs.save(any(EmergencyAlertLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = createService("2026-03-05T08:31:00Z").sendManualSos(user);

        assertTrue(result.accepted());
        assertEquals(2, result.alerts().size());
        assertTrue(result.alerts().stream().allMatch(alert -> "sent".equals(alert.status())));
        verify(whatsapp).sendGenericTemplate(eq("+5511999999999"), anyString());
        verify(email).sendEmergencyAlert(eq("trusted@example.com"), eq("Pedido de ajuda — Planner de Vida"), anyString());
    }

    @Test
    void sendsManualHelpOnlyThroughSelectedChannels() throws Exception {
        User user = mock(User.class);
        when(user.getId()).thenReturn(12L);
        EmergencyContactSettings contact = enabledContact();
        contact.setUserId(12L);
        contact.setNotifyWhatsapp(false);
        contact.setNotifyEmail(true);
        contact.setEmailAddress("trusted@example.com");
        when(contacts.findByUserId(12L)).thenReturn(Optional.of(contact));
        when(email.isEnabled()).thenReturn(true);
        when(email.sendEmergencyAlert(eq("trusted@example.com"), eq("Pedido de ajuda — Planner de Vida"), anyString()))
                .thenReturn(true);
        when(logs.findByUserIdAndAlertKeyAndChannel(eq(12L), anyString(), eq("email"))).thenReturn(Optional.empty());
        when(logs.save(any(EmergencyAlertLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = createService("2026-03-05T08:31:00Z").sendManualSos(user);

        assertTrue(result.accepted());
        assertEquals(1, result.alerts().size());
        assertEquals("email", result.alerts().getFirst().channel());
        verify(whatsapp, never()).sendGenericTemplate(any(), any());
        verify(email).sendEmergencyAlert(eq("trusted@example.com"), eq("Pedido de ajuda — Planner de Vida"), anyString());
    }

    @Test
    void doesNotSendAnAutomaticLateDoseAlertWhenThatMomentIsNotSelected() throws Exception {
        when(whatsapp.isConfigured()).thenReturn(true);
        EmergencyContactSettings contact = enabledContact();
        contact.setNotifyMedicationLate(false);
        when(contacts.findByEnabledTrueAndConsentTrue()).thenReturn(List.of(contact));

        createService("2026-03-05T08:31:00Z").scanScheduledAlerts();

        verify(medications, never()).findByUserIdAndActiveTrueOrderByTimeAsc(9L);
        verify(whatsapp, never()).sendGenericTemplate(any(), any());
    }

    @Test
    void recordsFailureAndDoesNotSendWhenContactHasNotAuthorizedAlerts() throws Exception {
        User user = mock(User.class);
        when(user.getId()).thenReturn(12L);
        EmergencyContactSettings contact = enabledContact();
        contact.setUserId(12L);
        contact.setConsent(false);
        when(contacts.findByUserId(12L)).thenReturn(Optional.of(contact));
        when(logs.save(any(EmergencyAlertLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = createService("2026-03-05T08:31:00Z").sendManualSos(user);

        assertFalse(result.accepted());
        assertEquals("failed", result.alerts().getFirst().status());
        assertEquals("none", result.alerts().getFirst().channel());
        verify(whatsapp, never()).sendGenericTemplate(any(), any());
        verify(email, never()).sendEmergencyAlert(anyString(), anyString(), anyString());
    }

    @Test
    void recordsProviderFailureForTheManualAlertChannel() throws Exception {
        User user = mock(User.class);
        when(user.getId()).thenReturn(12L);
        EmergencyContactSettings contact = enabledContact();
        contact.setUserId(12L);
        when(contacts.findByUserId(12L)).thenReturn(Optional.of(contact));
        when(whatsapp.isConfigured()).thenReturn(true);
        when(logs.findByUserIdAndAlertKeyAndChannel(eq(12L), anyString(), eq("whatsapp")))
                .thenReturn(Optional.empty());
        when(logs.save(any(EmergencyAlertLog.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(new java.io.IOException("provider down"))
                .when(whatsapp).sendGenericTemplate(any(), any());

        var result = createService("2026-03-05T08:31:00Z").sendManualSos(user);

        assertFalse(result.accepted());
        assertEquals("failed", result.alerts().getFirst().status());
        assertEquals("Delivery failed through whatsapp", result.alerts().getFirst().errorMessage());
    }

    private EmergencyAlertService createService(String instant) {
        return new EmergencyAlertService(
                contacts,
                logs,
                medications,
                taken,
                events,
                whatsapp,
                email,
                Clock.fixed(Instant.parse(instant), ZoneOffset.UTC)
        );
    }

    private EmergencyContactSettings enabledContact() {
        EmergencyContactSettings contact = new EmergencyContactSettings();
        contact.setUserId(9L);
        contact.setPhoneE164("+5511999999999");
        contact.setEnabled(true);
        contact.setConsent(true);
        contact.setNotifyWhatsapp(true);
        contact.setNotifyMedicationLate(true);
        contact.setNotifyUrgentEvents(true);
        contact.setMedicationLateMinutes(30);
        contact.setUrgentReminderMinutes(60);
        contact.setTimeZone("UTC");
        return contact;
    }
}
