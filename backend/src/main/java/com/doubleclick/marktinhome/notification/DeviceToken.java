package com.doubleclick.marktinhome.notification;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "device_tokens")
public class DeviceToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_id")
    private Long userId;
    private String token;
    private String platform;
    @Column(name = "updated_at")
    private Instant updatedAt;

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getToken() { return token; }
    public String getPlatform() { return platform; }
    public Instant getUpdatedAt() { return updatedAt; }
}
