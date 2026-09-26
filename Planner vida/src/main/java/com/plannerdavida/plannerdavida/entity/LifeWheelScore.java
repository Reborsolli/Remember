package com.plannerdavida.plannerdavida.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

@Entity @Table(name="life_wheel_scores", uniqueConstraints=@UniqueConstraint(columnNames={"user_id","area"}))
public class LifeWheelScore {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false, length=80) private String area;
 @Column(nullable=false) private Integer score;
 @JsonIgnore
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="user_id") private User user;
 public LifeWheelScore() {}
 public Long getId(){return id;} public String getArea(){return area;} public void setArea(String v){area=v;}
 public Integer getScore(){return score;} public void setScore(Integer v){score=v;}
 public User getUser(){return user;} public void setUser(User v){user=v;}
}
