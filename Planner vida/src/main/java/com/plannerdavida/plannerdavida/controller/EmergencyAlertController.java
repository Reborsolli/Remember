package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.EmergencyAlertLog;
import com.plannerdavida.plannerdavida.service.EmergencyAlertService;
import com.plannerdavida.plannerdavida.service.UserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/emergency-alerts")
public class EmergencyAlertController {
    private final EmergencyAlertService alerts;
    private final UserService users;

    public EmergencyAlertController(EmergencyAlertService alerts, UserService users) {
        this.alerts = alerts;
        this.users = users;
    }

    @GetMapping
    public List<AlertStatusResponse> history() {
        Long userId = users.defaultUser().getId();
        return alerts.recentDeliveries(userId).stream()
                .map(EmergencyAlertController::toResponse)
                .toList();
    }

    @PostMapping("/sos")
    public EmergencyAlertService.ManualAlertResult requestHelp() {
        return alerts.sendManualSos(users.defaultUser());
    }

    private static AlertStatusResponse toResponse(EmergencyAlertLog log) {
        return new AlertStatusResponse(
                log.getId(),
                log.getChannel(),
                log.getAlertType(),
                log.getStatus(),
                log.getSentAt(),
                log.getErrorMessage()
        );
    }

    public record AlertStatusResponse(
            Long id,
            String channel,
            String alertType,
            String status,
            Instant attemptedAt,
            String errorMessage
    ) {}
}
