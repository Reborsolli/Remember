package com.plannerdavida.plannerdavida.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalTime;

@Entity @Table(name="medications")
public class Medication {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private String name;
 @Column(nullable=false) private LocalTime time;
 private boolean active=true;
 @JsonIgnore
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="user_id") private User user;
 public Medication() {}
 public Long getId(){return id;} public String getName(){return name;} public void setName(String v){name=v;}
 public LocalTime getTime(){return time;} public void setTime(LocalTime v){time=v;}
 public boolean isActive(){return active;} public void setActive(boolean v){active=v;}
 public User getUser(){return user;} public void setUser(User v){user=v;}
}
