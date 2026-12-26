package com.doubleclick.marktinhome.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TrademarkRepository extends JpaRepository<Trademark, Long> {
    List<Trademark> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
