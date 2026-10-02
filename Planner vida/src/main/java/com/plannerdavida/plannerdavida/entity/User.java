package com.plannerdavida.plannerdavida.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "planner_users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable=false, length=120)
    private String name;

    @Column(nullable=false, unique=true, length=180)
    private String email;

    @Column(name="password_hash", length=500)
    private String passwordHash;

    @Column(name="google_subject", unique=true, length=255)
    private String googleSubject;

    public User() {}

    public User(String name, String email) {
        this.name=name;
        this.email=email;
    }

    public Long getId(){return id;}
    public String getName(){return name;}
    public String getEmail(){return email;}
    public String getPasswordHash(){return passwordHash;}

    public void setName(String v){name=v;}
    public void setEmail(String v){email=v;}
    public void setPasswordHash(String v){passwordHash=v;}
    public String getGoogleSubject(){return googleSubject;}
    public void setGoogleSubject(String v){googleSubject=v;}
}
