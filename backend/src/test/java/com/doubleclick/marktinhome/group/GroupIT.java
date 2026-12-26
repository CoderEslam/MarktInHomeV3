package com.doubleclick.marktinhome.group;

import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.upload.Upload;
import com.doubleclick.marktinhome.upload.UploadRepository;
import com.doubleclick.marktinhome.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GroupIT extends ApiTestBase {

    @Autowired UserRepository users;
    @Autowired UploadRepository uploads;
    @Autowired JdbcTemplate jdbc;
    private int seq;

    private long id(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private String uploaded(String email, String contentType) {
        String url = "/files/2026/12/g" + (seq++) + "-" + email.hashCode() + "-" + contentType.replace('/', '-');
        uploads.save(new Upload(id(email), url, contentType, 67L));
        return url;
    }

    private Map<String, Object> body(String name, String details, String imageUrl, String coverUrl) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", name);
        m.put("details", details);
        m.put("imageUrl", imageUrl);
        m.put("coverUrl", coverUrl);
        return m;
    }

    private ResultActions create(String token, Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/v1/groups").with(auth(token)).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }

    private ResultActions update(String token, String idOrLegacy, Map<String, Object> body) throws Exception {
        return mvc.perform(put("/api/v1/groups/" + idOrLegacy).with(auth(token))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private long createOk(String token, String name) throws Exception {
        String res = create(token, body(name, "About " + name, null, null)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("data").get("id").asLong();
    }

    @Test
    void createThenReadGroup() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        String res = create(a, body("Cairo Sellers", "Sellers in Cairo", null, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.owner.id").value(id("a@x.com")))
                .andExpect(jsonPath("$.data.isOwner").value(true))
                .andExpect(jsonPath("$.data.postCount").value(0))
                .andReturn().getResponse().getContentAsString();
        long gid = json.readTree(res).get("data").get("id").asLong();

        mvc.perform(get("/api/v1/groups/" + gid).with(auth(b)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Cairo Sellers"))
                .andExpect(jsonPath("$.data.details").value("Sellers in Cairo"))
                .andExpect(jsonPath("$.data.isOwner").value(false))
                .andExpect(jsonPath("$.data.shareUrl").value("marktinhome://group/" + gid))
                .andExpect(jsonPath("$.data.imageUrl").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void listIsNewestFirstAndSearchable() throws Exception {
        String a = register("a@x.com");
        long alpha = createOk(a, "Alpha");
        createOk(a, "Beta");
        jdbc.update("insert into posts (group_id, author_id, body) values (?, ?, 'hi')", alpha, id("a@x.com"));

        mvc.perform(get("/api/v1/groups").with(auth(a)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].name").value("Beta"))
                .andExpect(jsonPath("$.data[0].postCount").value(0))
                .andExpect(jsonPath("$.data[1].name").value("Alpha"))
                .andExpect(jsonPath("$.data[1].postCount").value(1))
                .andExpect(jsonPath("$.meta.current_page").value(1))
                .andExpect(jsonPath("$.meta.total").value(2));
        mvc.perform(get("/api/v1/groups?query=alp").with(auth(a)))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Alpha"));
        mvc.perform(get("/api/v1/groups?query=%25").with(auth(a)))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void searchMatchesEveryWordOfTheNameAndEscapesWildcards() throws Exception {
        String a = register("a@x.com");
        createOk(a, "Cairo Sellers");
        createOk(a, "Giza Sellers");
        createOk(a, "Sale 50% off");
        createOk(a, "Sale 500 off");

        mvc.perform(get("/api/v1/groups").param("query", "SELLERS cai").with(auth(a)))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Cairo Sellers"));
        mvc.perform(get("/api/v1/groups").param("query", "sellers").with(auth(a)))
                .andExpect(jsonPath("$.meta.total").value(2));
        mvc.perform(get("/api/v1/groups").param("query", "sellers luxor").with(auth(a)))
                .andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(get("/api/v1/groups").param("query", "50%").with(auth(a)))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Sale 50% off"));
        mvc.perform(get("/api/v1/groups").param("query", "").with(auth(a)))
                .andExpect(jsonPath("$.meta.total").value(4));
    }

    @Test
    void onlyOwnerEditsGroup() throws Exception {
        String a = register("a@x.com");
        String b = register("b@x.com");
        long gid = createOk(a, "Original");

        update(b, String.valueOf(gid), body("Hijacked", "x", null, null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the group's owner can change it."));
        assertEquals("Original", jdbc.queryForObject("select name from community_groups where id = ?", String.class, gid));

        update(a, String.valueOf(gid), body("Renamed", "new details", null, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Renamed"))
                .andExpect(jsonPath("$.data.details").value("new details"));
    }

    @Test
    void groupImagesMustBeOwnUploads() throws Exception {
        String a = register("a@x.com");
        register("b@x.com");
        String theirs = uploaded("b@x.com", "image/png");
        String pdf = uploaded("a@x.com", "application/pdf");
        String mine = uploaded("a@x.com", "image/png");

        create(a, body("G", "d", theirs, null)).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.imageUrl[0]").value("Upload the file first."));
        create(a, body("G", "d", null, pdf)).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.coverUrl[0]").value("Upload the file first."));
        create(a, body("G", "d", mine, null)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.imageUrl").value(mine));
    }

    @Test
    void editKeepsAnExistingLegacyImageUrl() throws Exception {
        String a = register("a@x.com");
        long gid = createOk(a, "Imported");
        String legacy = "https://firebasestorage.example/x.jpg";
        jdbc.update("update community_groups set image_url = ? where id = ?", legacy, gid);

        update(a, String.valueOf(gid), body("Imported 2", "d", legacy, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.imageUrl").value(legacy));
        assertEquals(legacy, jdbc.queryForObject("select image_url from community_groups where id = ?", String.class, gid));

        update(a, String.valueOf(gid), body("Imported 2", "d", null, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.imageUrl").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void groupByLegacyId() throws Exception {
        String a = register("a@x.com");
        long gid = createOk(a, "Old");
        jdbc.update("update community_groups set legacy_id = 'uid123:1650000000000' where id = ?", gid);

        mvc.perform(get("/api/v1/groups/uid123:1650000000000").with(auth(a)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(gid));
    }

    @Test
    void blankNameIs422() throws Exception {
        String a = register("a@x.com");
        create(a, body("  ", "d", null, null)).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.name[0]").value("Enter a name of up to 100 characters."));
        create(a, body("x".repeat(101), "d", null, null)).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.name[0]").value("Enter a name of up to 100 characters."));
        create(a, body("n", "x".repeat(2001), null, null)).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.details[0]").value("Enter details of up to 2000 characters."));
        create(a, body("n", "d", "x".repeat(1025), null)).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.data.errors.imageUrl[0]").value("The link is too long."));
    }

    @Test
    void unknownGroupIs404() throws Exception {
        String a = register("a@x.com");
        mvc.perform(get("/api/v1/groups/999").with(auth(a))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Group not found."));
        mvc.perform(get("/api/v1/groups/nope").with(auth(a))).andExpect(status().isNotFound());
    }

    @Test
    void groupsNeedAuth() throws Exception {
        mvc.perform(get("/api/v1/groups")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/groups").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
