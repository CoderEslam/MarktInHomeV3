package com.doubleclick.marktinhome.group;

import jakarta.persistence.*;

@Entity
@Table(name = "post_media")
public class PostMedia {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "post_id")
    private Long postId;
    private String url;
    @Enumerated(EnumType.STRING)
    private PostMediaType type;
    private int position;

    protected PostMedia() {}

    public PostMedia(Long postId, String url, PostMediaType type, int position) {
        this.postId = postId;
        this.url = url;
        this.type = type;
        this.position = position;
    }

    public Long getId() { return id; }
    public Long getPostId() { return postId; }
    public String getUrl() { return url; }
    public PostMediaType getType() { return type; }
    public int getPosition() { return position; }
}
