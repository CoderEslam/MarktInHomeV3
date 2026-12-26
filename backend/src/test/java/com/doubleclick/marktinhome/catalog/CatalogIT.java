package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.support.TestData;
import com.doubleclick.marktinhome.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CatalogIT extends ApiTestBase {

    @Autowired
    TestData data;

    @Autowired
    ProductRepository products;

    @Test
    void categoriesNestChildrenInOrder() throws Exception {
        ParentCategory second = data.parent("Second", 2);
        ParentCategory first = data.parent("First", 1);
        data.child(first, "B child");
        data.child(first, "A child");
        data.child(second, "C child");
        mvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].name").value("First"))
                .andExpect(jsonPath("$.data[0].sortOrder").value(1))
                .andExpect(jsonPath("$.data[0].children[0].name").value("A child"))
                .andExpect(jsonPath("$.data[0].children[1].name").value("B child"))
                .andExpect(jsonPath("$.data[0].children[0].parentId").value(first.getId()))
                .andExpect(jsonPath("$.data[1].name").value("Second"))
                .andExpect(jsonPath("$.data[1].children.length()").value(1));
    }

    @Test
    void productsFilterByChildCategoryAndPaginate() throws Exception {
        User seller = data.user("s@x.com");
        ParentCategory parent = data.parent("P", 1);
        ChildCategory a = data.child(parent, "A");
        ChildCategory b = data.child(parent, "B");
        for (int i = 0; i < 25; i++) data.product(seller, a, "A product " + i);
        for (int i = 0; i < 3; i++) data.product(seller, b, "B product " + i);
        mvc.perform(get("/api/v1/products").param("childCategoryId", String.valueOf(a.getId()))
                        .param("perPage", "10").param("page", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(5))
                .andExpect(jsonPath("$.meta.total").value(25))
                .andExpect(jsonPath("$.meta.last_page").value(3));
        mvc.perform(get("/api/v1/products").param("parentCategoryId", String.valueOf(parent.getId())))
                .andExpect(jsonPath("$.meta.total").value(28));
    }

    @Test
    void searchFindsByNameAndRecordsRecentSearch() throws Exception {
        User seller = data.user("s@x.com");
        ChildCategory c = data.child(data.parent("P", 1), "C");
        data.product(seller, c, "Red Shoes");
        data.product(seller, c, "Blue Hat");
        String token = register("buyer@x.com");
        mvc.perform(get("/api/v1/products").param("query", " shoes ").with(auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Red Shoes"));
        mvc.perform(get("/api/v1/products").param("query", "SHOES").with(auth(token)));
        mvc.perform(get("/api/v1/home").with(auth(token)))
                .andExpect(jsonPath("$.data.recentSearches.length()").value(1))
                .andExpect(jsonPath("$.data.recentSearches[0]").value("SHOES"));
        // substring match (LIKE)
        mvc.perform(get("/api/v1/products").param("query", "hoe"))
                .andExpect(jsonPath("$.data.length()").value(1));
        // anonymous: nothing recorded
        mvc.perform(get("/api/v1/home")).andExpect(jsonPath("$.data.recentSearches.length()").value(0));
    }

    @Test
    void searchMatchesEveryWordAndEscapesWildcards() throws Exception {
        User seller = data.user("s@x.com");
        ChildCategory c = data.child(data.parent("P", 1), "C");
        data.product(seller, c, "Red desk lamp");
        data.product(seller, c, "Blue desk lamp");
        Product office = data.product(seller, c, "Office chair");
        office.setKeywords("ergonomic red");
        products.save(office);
        data.product(seller, c, "Sale 50% off");
        data.product(seller, c, "Sale 500 off");
        data.product(seller, c, "a_b cable");
        data.product(seller, c, "axb cable");
        data.product(seller, c, "back\\slash tool");
        data.product(seller, c, "backxslash tool");

        // every word must match, in any order, case-insensitively
        mvc.perform(get("/api/v1/products").param("query", "LAMP red"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Red desk lamp"));
        // a word may match the name or the keywords
        mvc.perform(get("/api/v1/products").param("query", "red chair"))
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Office chair"));
        mvc.perform(get("/api/v1/products").param("query", "red"))
                .andExpect(jsonPath("$.meta.total").value(2));
        mvc.perform(get("/api/v1/products").param("query", "red  desk   lamp  missing"))
                .andExpect(jsonPath("$.meta.total").value(0));
        // %, _ and \ match literally
        mvc.perform(get("/api/v1/products").param("query", "50%"))
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Sale 50% off"));
        mvc.perform(get("/api/v1/products").param("query", "a_b"))
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].name").value("a_b cable"));
        mvc.perform(get("/api/v1/products").param("query", "k\\s"))
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].name").value("back\\slash tool"));
        // an empty or blank query is no filter
        mvc.perform(get("/api/v1/products").param("query", "   "))
                .andExpect(jsonPath("$.meta.total").value(9));
        mvc.perform(get("/api/v1/products").param("query", ""))
                .andExpect(jsonPath("$.meta.total").value(9));
    }

    @Test
    void recentSearchesKeepNewestTwenty() throws Exception {
        String token = register("buyer@x.com");
        for (int i = 1; i <= 22; i++) {
            mvc.perform(get("/api/v1/products").param("query", "q" + i).with(auth(token)));
        }
        mvc.perform(get("/api/v1/home").with(auth(token)))
                .andExpect(jsonPath("$.data.recentSearches.length()").value(20))
                .andExpect(jsonPath("$.data.recentSearches[0]").value("q22"))
                .andExpect(jsonPath("$.data.recentSearches[19]").value("q3"));
    }

    @Test
    void topDealsSortByDiscount() throws Exception {
        User seller = data.user("s@x.com");
        ChildCategory c = data.child(data.parent("P", 1), "C");
        data.product(seller, c, "ten", "10.00", 10);
        data.product(seller, c, "forty", "10.00", 40);
        data.product(seller, c, "zero", "10.00", 0);
        mvc.perform(get("/api/v1/products").param("sort", "top_deals"))
                .andExpect(jsonPath("$.data[0].discount").value(40))
                .andExpect(jsonPath("$.data[1].discount").value(10))
                .andExpect(jsonPath("$.data[2].discount").value(0))
                .andExpect(jsonPath("$.data[0].price").value(6.0))
                .andExpect(jsonPath("$.data[0].lastPrice").value(10.0));
        var rows = json.readTree(mvc.perform(get("/api/v1/products")).andReturn().getResponse().getContentAsString())
                .get("data");
        for (var r : rows) {
            var price = r.get("price").decimalValue();
            var last = r.get("lastPrice").decimalValue();
            org.junit.jupiter.api.Assertions.assertTrue(last.compareTo(price) >= 0);
            var expected = last.subtract(price).multiply(java.math.BigDecimal.valueOf(100))
                    .divide(last, 2, java.math.RoundingMode.HALF_UP);
            org.junit.jupiter.api.Assertions.assertEquals(0, expected.compareTo(r.get("discount").decimalValue()));
        }
    }

    @Test
    void priceSortsUseSellingPrice() throws Exception {
        User seller = data.user("s@x.com");
        ChildCategory c = data.child(data.parent("P", 1), "C");
        // selling prices 50, 80, 100 while original prices are 100, 90, 200 (different order)
        data.product(seller, c, "mid", "100.00", 50);
        data.product(seller, c, "low", "90.00", 10);
        data.product(seller, c, "high", "200.00", 50);
        data.product(seller, c, "top", "100.00", 0);
        mvc.perform(get("/api/v1/products").param("sort", "price_asc"))
                .andExpect(jsonPath("$.data[0].price").value(50.0))
                .andExpect(jsonPath("$.data[1].price").value(81.0))
                .andExpect(jsonPath("$.data[2].price").value(100.0))
                .andExpect(jsonPath("$.data[3].price").value(100.0));
        mvc.perform(get("/api/v1/products").param("sort", "price_desc"))
                .andExpect(jsonPath("$.data[0].price").value(100.0))
                .andExpect(jsonPath("$.data[2].price").value(81.0))
                .andExpect(jsonPath("$.data[3].price").value(50.0));
    }

    @Test
    void productDetailAndLegacyId() throws Exception {
        User seller = data.user("s@x.com");
        ChildCategory c = data.child(data.parent("P", 1), "C");
        Product p = data.withLegacyId(data.product(seller, c, "Legacy", "4.50", 0), "-NabcXYZ123");
        data.colorAndSize(p, "Red", "#ff0000", "M");
        String byId = mvc.perform(get("/api/v1/products/" + p.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.price").value(4.5))
                .andExpect(jsonPath("$.data.images.length()").value(1))
                .andExpect(jsonPath("$.data.colors[0].hex").value("#ff0000"))
                .andExpect(jsonPath("$.data.sizes[0]").value("M"))
                .andExpect(jsonPath("$.data.parentCategory.name").value("P"))
                .andExpect(jsonPath("$.data.childCategory.name").value("C"))
                .andExpect(jsonPath("$.data.seller.id").value(seller.getId()))
                .andExpect(jsonPath("$.data.myRating").doesNotExist())
                .andExpect(jsonPath("$.data.isFavorite").value(false))
                .andExpect(jsonPath("$.data.shareUrl").value("marktinhome://product/" + p.getId()))
                .andReturn().getResponse().getContentAsString();
        mvc.perform(get("/api/v1/products/-NabcXYZ123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(p.getId()));
        // money is a JSON number, not a string
        org.junit.jupiter.api.Assertions.assertTrue(json.readTree(byId).get("data").get("price").isNumber());
    }

    @Test
    void unknownProductIs404() throws Exception {
        mvc.perform(get("/api/v1/products/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Product not found."));
    }

    @Test
    void homeHasSectionsPerCategory() throws Exception {
        User seller = data.user("s@x.com");
        ParentCategory p1 = data.parent("One", 1);
        ParentCategory p2 = data.parent("Two", 2);
        ParentCategory empty = data.parent("Empty", 3);
        data.child(empty, "none");
        data.product(seller, data.child(p1, "c1"), "p1", "10.00", 20);
        data.product(seller, data.child(p2, "c2"), "p2");
        data.trademark("Acme");
        data.ad("Sale");
        mvc.perform(get("/api/v1/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sections.length()").value(2))
                .andExpect(jsonPath("$.data.sections[0].category.name").value("One"))
                .andExpect(jsonPath("$.data.sections[0].products[0].name").value("p1"))
                .andExpect(jsonPath("$.data.sections[0].products[0].imageUrl").exists())
                .andExpect(jsonPath("$.data.topDeals.length()").value(1))
                .andExpect(jsonPath("$.data.categories.length()").value(3))
                .andExpect(jsonPath("$.data.trademarks[0].name").value("Acme"))
                .andExpect(jsonPath("$.data.ads[0].text").value("Sale"));
    }

    @Test
    void badSortIs422() throws Exception {
        mvc.perform(get("/api/v1/products").param("sort", "cheapest"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.sort[0]").exists());
    }

    @Test
    void onlyFirstPageRecordsRecentSearch() throws Exception {
        String token = register("buyer@x.com");
        mvc.perform(get("/api/v1/products").param("query", "abc").param("page", "2").with(auth(token)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/home").with(auth(token)))
                .andExpect(jsonPath("$.data.recentSearches.length()").value(0));
        mvc.perform(get("/api/v1/products").param("query", "abc").param("page", "1").with(auth(token)));
        mvc.perform(get("/api/v1/home").with(auth(token)))
                .andExpect(jsonPath("$.data.recentSearches.length()").value(1));
    }

    @Test
    void hugePageNumberIsEmptyNot500() throws Exception {
        mvc.perform(get("/api/v1/products").param("page", "999999999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(get("/api/v1/products").param("page", "2147483647").param("perPage", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }
}
