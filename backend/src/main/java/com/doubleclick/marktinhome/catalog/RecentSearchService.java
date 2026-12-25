package com.doubleclick.marktinhome.catalog;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RecentSearchService {

    static final int KEEP = 20;

    private final RecentSearchRepository repo;

    public RecentSearchService(RecentSearchRepository repo) {
        this.repo = repo;
    }

    /** Stores the trimmed query on top of the user's list (case-insensitive de-dup), keeping the newest 20. */
    @Transactional
    public void record(long userId, String query) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) {
            return;
        }
        if (q.length() > 255) {
            q = q.substring(0, 255);
        }
        repo.deleteDuplicates(userId, q);
        repo.save(new RecentSearch(userId, q));
        List<RecentSearch> all = repo.findByUserIdOrderBySearchedAtDescIdDesc(userId);
        if (all.size() > KEEP) {
            repo.deleteByIds(all.subList(KEEP, all.size()).stream().map(RecentSearch::getId).toList());
        }
    }

    @Transactional(readOnly = true)
    public List<String> list(Long userId) {
        if (userId == null) {
            return List.of();
        }
        return repo.findByUserIdOrderBySearchedAtDescIdDesc(userId).stream()
                .limit(KEEP).map(RecentSearch::getQuery).toList();
    }
}
