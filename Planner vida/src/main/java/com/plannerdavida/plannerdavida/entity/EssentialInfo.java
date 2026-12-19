package com.plannerdavida.plannerdavida.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "essential_info")
public class EssentialInfo {
    @Id
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "important_contacts", nullable = false, columnDefinition = "TEXT")
    private String importantContacts = "";

    @Column(nullable = false, columnDefinition = "TEXT")
    private String allergies = "";

    @Column(name = "blood_type", nullable = false, length = 20)
    private String bloodType = "";

    @Column(name = "continuous_medications", nullable = false, columnDefinition = "TEXT")
    private String continuousMedications = "";

    @Column(name = "important_locations", nullable = false, columnDefinition = "TEXT")
    private String importantLocations = "";

    @Column(name = "emergency_instructions", nullable = false, columnDefinition = "TEXT")
    private String emergencyInstructions = "";

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getImportantContacts() { return importantContacts; }
    public void setImportantContacts(String importantContacts) { this.importantContacts = importantContacts; }
    public String getAllergies() { return allergies; }
    public void setAllergies(String allergies) { this.allergies = allergies; }
    public String getBloodType() { return bloodType; }
    public void setBloodType(String bloodType) { this.bloodType = bloodType; }
    public String getContinuousMedications() { return continuousMedications; }
    public void setContinuousMedications(String continuousMedications) { this.continuousMedications = continuousMedications; }
    public String getImportantLocations() { return importantLocations; }
    public void setImportantLocations(String importantLocations) { this.importantLocations = importantLocations; }
    public String getEmergencyInstructions() { return emergencyInstructions; }
    public void setEmergencyInstructions(String emergencyInstructions) { this.emergencyInstructions = emergencyInstructions; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
