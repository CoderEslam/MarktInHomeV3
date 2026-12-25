package com.doubleclick.marktinhome.catalog;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "recent_searches")
public class RecentSearch {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_id")
    private Long userId;
    private String query;
    @Column(name = "searched_at")
    private Instant searchedAt = com.doubleclick.marktinhome.common.Timestamps.now();

    public RecentSearch() { }
    public RecentSearch(Long userId, String query) { this.userId = userId; this.query = query; }
    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getQuery() { return query; }
}
