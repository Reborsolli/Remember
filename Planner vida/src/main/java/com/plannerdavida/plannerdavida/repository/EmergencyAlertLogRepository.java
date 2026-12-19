package com.plannerdavida.plannerdavida.repository;

import com.plannerdavida.plannerdavida.entity.EmergencyAlertLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EmergencyAlertLogRepository extends JpaRepository<EmergencyAlertLog, Long> {
    Optional<EmergencyAlertLog> findByUserIdAndAlertKeyAndChannel(Long userId, String alertKey, String channel);
    List<EmergencyAlertLog> findTop20ByUserIdOrderBySentAtDesc(Long userId);
}
