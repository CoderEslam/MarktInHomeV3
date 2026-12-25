package com.doubleclick.marktinhome.story;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface StoryRepository extends JpaRepository<Story, Long> {

    /** Unexpired stories of the given users, oldest first. */
    @Query("select s from Story s where s.userId in ?1 and s.expiresAt > ?2 order by s.createdAt asc, s.id asc")
    List<Story> findLive(Collection<Long> userIds, Instant now);

    @Modifying
    @Query("delete from Story s where s.expiresAt <= ?1")
    int deleteExpired(Instant now);
}
