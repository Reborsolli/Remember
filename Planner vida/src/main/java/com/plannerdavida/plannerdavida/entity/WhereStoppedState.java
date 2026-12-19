package com.plannerdavida.plannerdavida.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "where_stopped_state")
public class WhereStoppedState {
    @Id
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "note_text", nullable = false, length = 280)
    private String noteText;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getNoteText() { return noteText; }
    public void setNoteText(String noteText) { this.noteText = noteText; }
    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }
}
