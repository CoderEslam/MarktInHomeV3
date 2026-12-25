package com.doubleclick.marktinhome.story;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Hourly sweep of expired stories; the feed already hides them, this only reclaims rows. */
@Component
@ConditionalOnProperty(name = "app.story-cleanup.enabled", havingValue = "true", matchIfMissing = true)
public class StoryCleanup {

    private final StoryService stories;

    public StoryCleanup(StoryService stories) {
        this.stories = stories;
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1M")
    public void run() {
        stories.deleteExpired();
    }
}
