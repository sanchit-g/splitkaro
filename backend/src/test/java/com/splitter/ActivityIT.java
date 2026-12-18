package com.splitter;

import com.jayway.jsonpath.JsonPath;
import com.splitter.application.port.UserRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import com.splitter.domain.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Map;

import static com.splitter.TestPrincipals.principalFor;
import static com.splitter.TestPrincipals.signUp;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Both feeds over HTTP against real MySQL: every write path logs, in order, for members only. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class ActivityIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    @Autowired
    JdbcTemplate jdbc;

    private User asha;
    private User bharat;
    private User chetan;
    private User mallory;
    private long group;
    private String token;

    @BeforeEach
    void setUp() throws Exception {
        asha = signUp(users, "Asha");
        bharat = signUp(users, "Bharat");
        chetan = signUp(users, "Chetan");
        mallory = signUp(users, "Mallory");

        String created = mvc.perform(as(asha, post("/api/groups")).content("{\"name\":\"Goa Trip\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        group = ((Number) JsonPath.read(created, "$.id")).longValue();
        String invite = mvc.perform(as(asha, post(path("/invite"))))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(invite, "$.token");
    }

    @Test
    @DisplayName("the whole lifecycle appears in the group feed, newest first, one entry per change")
    void lifecycle() throws Exception {
        join(bharat);
        join(bharat); // opening the link twice is not a second join
        join(chetan);
        mvc.perform(as(asha, patch("/api/groups/" + group)).content("{\"name\":\"Goa 2026\"}"))
                .andExpect(status().isOk());
        long dinner = spend(asha, "400", asha, bharat);
        mvc.perform(as(bharat, put(path("/expenses/" + dinner))).content(expenseJson(asha, "450", 0, asha, bharat)))
                .andExpect(status().isOk());
        long settlement = settle(bharat, id(bharat), id(asha), "225");
        mvc.perform(as(asha, delete(path("/settlements/" + settlement)))).andExpect(status().isNoContent());
        mvc.perform(as(asha, delete(path("/expenses/" + dinner)))).andExpect(status().isNoContent());
        mvc.perform(as(chetan, delete("/api/groups/" + group + "/members/me"))).andExpect(status().isNoContent());
        join(chetan);
        mvc.perform(as(asha, delete("/api/groups/" + group + "/members/" + id(chetan))))
                .andExpect(status().isNoContent());

        String feed = mvc.perform(as(bharat, get(path("/activity"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextCursor").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        List<String> types = JsonPath.read(feed, "$.items[*].type");
        assertThat(types).containsExactly(
                "MEMBER_REMOVED", "MEMBER_JOINED", "MEMBER_LEFT", "EXPENSE_DELETED", "SETTLEMENT_DELETED",
                "SETTLEMENT_RECORDED", "EXPENSE_UPDATED", "EXPENSE_ADDED", "GROUP_RENAMED",
                "MEMBER_JOINED", "MEMBER_JOINED", "GROUP_CREATED");

        mvc.perform(as(bharat, get(path("/activity"))))
                .andExpect(jsonPath("$.items[0].actor.name").value("Asha"))
                .andExpect(jsonPath("$.items[0].details.member.name").value("Chetan"))
                .andExpect(jsonPath("$.items[0].groupName").value("Goa 2026"))
                .andExpect(jsonPath("$.items[6].actor.name").value("Bharat"))
                .andExpect(jsonPath("$.items[6].details.before.amount").value("400.00"))
                .andExpect(jsonPath("$.items[6].details.after.amount").value("450.00"))
                .andExpect(jsonPath("$.items[6].details.sharesChanged").value(true))
                .andExpect(jsonPath("$.items[5].details.from.name").value("Bharat"))
                .andExpect(jsonPath("$.items[5].details.amount").value("225.00"))
                // The deleted expense is still named, from the snapshot.
                .andExpect(jsonPath("$.items[3].details.expense.description").value("Spend"))
                .andExpect(jsonPath("$.items[8].details.from").value("Goa Trip"))
                .andExpect(jsonPath("$.items[8].details.to").value("Goa 2026"))
                .andExpect(jsonPath("$.items[11].details.name").value("Goa Trip"));
    }

    @Test
    @DisplayName("an edit does not rewrite the entry for when it was added")
    void historyIsASnapshot() throws Exception {
        join(bharat);
        long dinner = spend(asha, "300", asha, bharat);
        mvc.perform(as(asha, put(path("/expenses/" + dinner))).content(expenseJson(asha, "350", 0, asha, bharat)))
                .andExpect(status().isOk());

        mvc.perform(as(asha, get(path("/activity"))))
                .andExpect(jsonPath("$.items[0].type").value("EXPENSE_UPDATED"))
                .andExpect(jsonPath("$.items[1].type").value("EXPENSE_ADDED"))
                .andExpect(jsonPath("$.items[1].details.expense.amount").value("300.00"))
                .andExpect(jsonPath("$.items[1].details.expenseId").value(dinner));
    }

    @Test
    @DisplayName("an outsider gets 404 for a group feed, as for any group they are not in")
    void outsidersGet404() throws Exception {
        mvc.perform(as(mallory, get(path("/activity")))).andExpect(status().isNotFound());
        mvc.perform(get(path("/activity"))).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("a refused write leaves no entry behind")
    void refusedWritesLogNothing() throws Exception {
        join(bharat);
        spend(asha, "100", asha, bharat);
        // Bharat owes 50, so cannot leave: 409, and no MEMBER_LEFT.
        mvc.perform(as(bharat, delete("/api/groups/" + group + "/members/me"))).andExpect(status().isConflict());

        mvc.perform(as(asha, get(path("/activity"))))
                .andExpect(jsonPath("$.items[0].type").value("EXPENSE_ADDED"));
    }

    @Test
    @DisplayName("my feed merges my groups, names each, and drops a group once I leave it")
    void myFeed() throws Exception {
        join(bharat);
        String other = mvc.perform(as(bharat, post("/api/groups")).content("{\"name\":\"Flat\"}"))
                .andReturn().getResponse().getContentAsString();
        long flat = ((Number) JsonPath.read(other, "$.id")).longValue();

        mvc.perform(as(bharat, get("/api/activity")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[0].groupId").value(flat))
                .andExpect(jsonPath("$.items[0].groupName").value("Flat"))
                .andExpect(jsonPath("$.items[1].groupName").value("Goa Trip"));
        mvc.perform(as(mallory, get("/api/activity"))).andExpect(jsonPath("$.items.length()").value(0));

        mvc.perform(as(bharat, delete("/api/groups/" + group + "/members/me"))).andExpect(status().isNoContent());
        mvc.perform(as(bharat, get("/api/activity")))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].groupId").value(flat));
    }

    @Test
    @DisplayName("pages follow each other with no gaps or repeats")
    void pages() throws Exception {
        join(bharat);
        for (int i = 0; i < 5; i++) {
            spend(asha, "10", asha, bharat);
        }
        List<Integer> seen = new java.util.ArrayList<>();
        String after = null;
        do {
            MockHttpServletRequestBuilder request = get(path("/activity")).param("limit", "3");
            if (after != null) {
                request = request.param("after", after);
            }
            String page = mvc.perform(as(asha, request)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            seen.addAll(JsonPath.read(page, "$.items[*].id"));
            after = JsonPath.read(page, "$.nextCursor");
        } while (after != null);

        assertThat(seen).hasSize(7).doesNotHaveDuplicates();
        assertThat(seen).isSortedAccordingTo(java.util.Comparator.reverseOrder());
    }

    @Test
    @DisplayName("details are stored as a JSON object, with money in paise")
    void storedAsJson() throws Exception {
        join(bharat);
        spend(asha, "300.50", asha, bharat);

        Map<String, Object> row = jdbc.queryForMap("""
                select json_type(details) as kind, details->>'$.amountPaise' as paise, subject_id
                from activity where group_id = ? and type = 'EXPENSE_ADDED'""", group);
        assertThat(row.get("kind")).isEqualTo("OBJECT");
        assertThat(row.get("paise")).isEqualTo("30050");
        assertThat(row.get("subject_id")).isNotNull();
    }

    // --- helpers ------------------------------------------------------------------------

    private MockHttpServletRequestBuilder as(User user, MockHttpServletRequestBuilder request) {
        return request.with(oidcLogin().oidcUser(principalFor(user))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON);
    }

    private String path(String suffix) {
        return "/api/groups/" + group + suffix;
    }

    private long id(User user) {
        return user.id().value();
    }

    private void join(User user) throws Exception {
        mvc.perform(as(user, post("/api/invites/" + token + "/accept"))).andExpect(status().isOk());
    }

    private static String expenseJson(User payer, String amount, Integer version, User... participants) {
        StringBuilder people = new StringBuilder();
        for (User p : participants) {
            people.append(people.isEmpty() ? "" : ",").append("{\"userId\":").append(p.id().value()).append('}');
        }
        String versionField = version == null ? "" : ",\"version\":" + version;
        return """
                {"description":"Spend","amount":"%s","paidBy":%d,"splitType":"EQUAL","participants":[%s]%s}"""
                .formatted(amount, payer.id().value(), people, versionField);
    }

    private long spend(User payer, String amount, User... participants) throws Exception {
        String body = mvc.perform(as(payer, post(path("/expenses"))).content(expenseJson(payer, amount, null, participants)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long settle(User as, long from, long to, String amount) throws Exception {
        String body = mvc.perform(as(as, post(path("/settlements")))
                        .content("{\"fromUserId\":%d,\"toUserId\":%d,\"amount\":\"%s\"}".formatted(from, to, amount)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }
}
