package com.doubleclick.marktinhome.upload;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "uploads")
public class Upload {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "owner_id")
    private Long ownerId;
    private String url;
    @Column(name = "content_type")
    private String contentType;
    @Column(name = "size_bytes")
    private Long sizeBytes;
    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    protected Upload() {}

    public Upload(Long ownerId, String url, String contentType, Long sizeBytes) {
        this.ownerId = ownerId;
        this.url = url;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
    }

    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public String getUrl() { return url; }
    public String getContentType() { return contentType; }
    public Long getSizeBytes() { return sizeBytes; }
}
