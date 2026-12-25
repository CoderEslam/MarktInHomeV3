package com.doubleclick.marktinhome.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.util.Collection;
import java.util.List;

public interface RecentSearchRepository extends JpaRepository<RecentSearch, Long> {
    List<RecentSearch> findByUserIdOrderBySearchedAtDescIdDesc(Long userId);

    @Modifying
    @Query("delete from RecentSearch r where r.userId = ?1 and lower(r.query) = lower(?2)")
    void deleteDuplicates(Long userId, String query);

    @Modifying
    @Query("delete from RecentSearch r where r.id in ?1")
    void deleteByIds(Collection<Long> ids);
}
