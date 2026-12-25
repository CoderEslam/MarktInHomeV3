package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.support.TestData;
import com.doubleclick.marktinhome.user.User;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** Proves home and product list statement counts do not grow with the number of products. */
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class QueryCountIT extends ApiTestBase {

    @Autowired TestData data;
    @Autowired EntityManagerFactory emf;

    private long count(String url) throws Exception {
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        mvc.perform(get(url));
        return stats.getPrepareStatementCount();
    }

    @Test
    void homeAndListQueryCountsDoNotGrowWithProducts() throws Exception {
        User seller = data.user("s@x.com");
        ChildCategory a = data.child(data.parent("A", 1), "a");
        ChildCategory b = data.child(data.parent("B", 2), "b");
        data.product(seller, a, "one", "10.00", 10);
        data.product(seller, b, "two", "10.00", 10);
        long homeSmall = count("/api/v1/home");
        long listSmall = count("/api/v1/products?perPage=50");
        for (int i = 0; i < 12; i++) {
            data.product(seller, a, "a" + i, "10.00", 5);
            data.product(seller, b, "b" + i, "10.00", 5);
        }
        System.out.println("QUERY COUNTS home=" + homeSmall + " list=" + listSmall);
        assertEquals(homeSmall, count("/api/v1/home"));
        assertEquals(listSmall, count("/api/v1/products?perPage=50"));
    }
}
