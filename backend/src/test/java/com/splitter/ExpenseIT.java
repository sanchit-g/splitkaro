package com.splitter;

import com.jayway.jsonpath.JsonPath;
import com.splitter.application.port.UserRepository;
import com.splitter.domain.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static com.splitter.TestPrincipals.principalFor;
import static com.splitter.TestPrincipals.signUp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Expenses over HTTP, against a real MySQL, including who may see and change them. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class ExpenseIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    @Autowired
    JdbcTemplate jdbc;

    private User alice;
    private User bob;
    private User mallory;
    private long group;

    @BeforeEach
    void setUp() throws Exception {
        alice = signUp(users, "Alice");
        bob = signUp(users, "Bob");
        mallory = signUp(users, "Mallory");
        group = createGroupWith(alice, bob);
    }

    // --- helpers ------------------------------------------------------------------------

    private MockHttpServletRequestBuilder as(User user, MockHttpServletRequestBuilder request) {
        return request.with(oidcLogin().oidcUser(principalFor(user))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON);
    }

    private long createGroupWith(User creator, User member) throws Exception {
        String created = mvc.perform(as(creator, post("/api/groups")).content("{\"name\":\"Goa Trip\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();

        String invite = mvc.perform(as(creator, post("/api/groups/" + id + "/invite")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(invite, "$.token");
        mvc.perform(as(member, post("/api/invites/" + token + "/accept"))).andExpect(status().isOk());
        return id;
    }

    private String equalSplit(String description, String amount, User payer, User... participants) {
        StringBuilder people = new StringBuilder();
        for (User p : participants) {
            if (!people.isEmpty()) {
                people.append(',');
            }
            people.append("{\"userId\":").append(p.id().value()).append('}');
        }
        return """
                {"description":"%s","amount":"%s","paidBy":%d,"splitType":"EQUAL","participants":[%s]}"""
                .formatted(description, amount, payer.id().value(), people);
    }

    private long addExpense(User as, String json) throws Exception {
        String body = mvc.perform(as(as, post(expenses())).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String expenses() {
        return "/api/groups/" + group + "/expenses";
    }

    // --- recording ----------------------------------------------------------------------

    @Test
    @DisplayName("recording an expense returns the shares the server worked out, as exact strings")
    void recordsWithServerComputedShares() throws Exception {
        mvc.perform(as(alice, post(expenses())).content(equalSplit("Dinner", "100.01", alice, alice, bob)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value("100.01"))
                .andExpect(jsonPath("$.paidBy").value(alice.id().value()))
                .andExpect(jsonPath("$.shares[0].amount").value("50.01"))
                .andExpect(jsonPath("$.shares[1].amount").value("50.00"))
                .andExpect(jsonPath("$.shares[0].value").doesNotExist())
                .andExpect(jsonPath("$.version").value(0));
    }

    @Test
    @DisplayName("a percentage split keeps what was entered alongside what it came to")
    void keepsInputsAndShares() throws Exception {
        String json = """
                {"description":"Hotel","amount":"2400","paidBy":%d,"splitType":"PERCENTAGE",
                 "participants":[{"userId":%d,"value":"40"},{"userId":%d,"value":"60"}]}"""
                .formatted(alice.id().value(), alice.id().value(), bob.id().value());
        long id = addExpense(alice, json);

        mvc.perform(as(bob, get(expenses() + "/" + id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.splitType").value("PERCENTAGE"))
                .andExpect(jsonPath("$.shares[0].value").value("40"))
                .andExpect(jsonPath("$.shares[0].amount").value("960.00"))
                .andExpect(jsonPath("$.shares[1].value").value("60"))
                .andExpect(jsonPath("$.shares[1].amount").value("1440.00"));
    }

    @Test
    @DisplayName("percentages that do not reach 100 are refused with a reason the caller can act on")
    void explainsAnUnsplittableRequest() throws Exception {
        String json = """
                {"description":"Hotel","amount":"100","paidBy":%d,"splitType":"PERCENTAGE",
                 "participants":[{"userId":%d,"value":"40"},{"userId":%d,"value":"50"}]}"""
                .formatted(alice.id().value(), alice.id().value(), bob.id().value());

        mvc.perform(as(alice, post(expenses())).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("add up to 100")));
    }

    @Test
    @DisplayName("a participant from outside the group is refused")
    void refusesOutsiders() throws Exception {
        mvc.perform(as(alice, post(expenses())).content(equalSplit("Dinner", "10", alice, alice, mallory)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("not a member")));
    }

    @Test
    @DisplayName("an amount sent as a JSON number or with three decimals is refused by validation")
    void amountsMustBeExactStrings() throws Exception {
        mvc.perform(as(alice, post(expenses())).content(equalSplit("Dinner", "10.001", alice, alice)))
                .andExpect(status().isBadRequest());
        mvc.perform(as(alice, post(expenses())).content(equalSplit("Dinner", "-5", alice, alice)))
                .andExpect(status().isBadRequest());
    }

    // --- who may see it -----------------------------------------------------------------

    @Test
    @DisplayName("someone outside the group gets 404 on every route, as if the group did not exist")
    void outsidersSeeNothing() throws Exception {
        long id = addExpense(alice, equalSplit("Dinner", "10", alice, alice, bob));

        mvc.perform(as(mallory, get(expenses()))).andExpect(status().isNotFound());
        mvc.perform(as(mallory, get(expenses() + "/" + id))).andExpect(status().isNotFound());
        mvc.perform(as(mallory, post(expenses())).content(equalSplit("X", "1", mallory, mallory)))
                .andExpect(status().isNotFound());
        mvc.perform(as(mallory, delete(expenses() + "/" + id))).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("an expense id from another group is not found through this one")
    void scopedToTheGroup() throws Exception {
        long otherGroup = createGroupWith(alice, mallory);
        String body = mvc.perform(as(alice, post("/api/groups/" + otherGroup + "/expenses"))
                        .content(equalSplit("Rent", "10", alice, alice, mallory)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long elsewhere = ((Number) JsonPath.read(body, "$.id")).longValue();

        mvc.perform(as(bob, get(expenses() + "/" + elsewhere))).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("every route needs a signed-in caller")
    void needsAuth() throws Exception {
        mvc.perform(get(expenses())).andExpect(status().isUnauthorized());
    }

    // --- editing ------------------------------------------------------------------------

    private String replacement(long version, String amount) {
        return """
                {"version":%d,"description":"Dinner (fixed)","amount":"%s","paidBy":%d,"splitType":"EQUAL",
                 "participants":[{"userId":%d},{"userId":%d}]}"""
                .formatted(version, amount, bob.id().value(), alice.id().value(), bob.id().value());
    }

    @Test
    @DisplayName("any member may replace an expense; the version moves on and the shares are redone")
    void anyMemberMayReplace() throws Exception {
        long id = addExpense(alice, equalSplit("Dinner", "100", alice, alice, bob));

        mvc.perform(as(bob, put(expenses() + "/" + id)).content(replacement(0, "300")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Dinner (fixed)"))
                .andExpect(jsonPath("$.paidBy").value(bob.id().value()))
                .andExpect(jsonPath("$.shares[0].amount").value("150.00"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.createdBy").value(alice.id().value()));
    }

    @Test
    @DisplayName("the second of two edits made from the same copy is refused with 409")
    void staleEditIsAConflict() throws Exception {
        long id = addExpense(alice, equalSplit("Dinner", "100", alice, alice, bob));

        mvc.perform(as(alice, put(expenses() + "/" + id)).content(replacement(0, "200")))
                .andExpect(status().isOk());
        mvc.perform(as(bob, put(expenses() + "/" + id)).content(replacement(0, "300")))
                .andExpect(status().isConflict());

        mvc.perform(as(bob, get(expenses() + "/" + id)))
                .andExpect(jsonPath("$.amount").value("200.00"))
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    @DisplayName("changing who is in the split replaces the share rows cleanly")
    void participantsCanChange() throws Exception {
        long id = addExpense(alice, equalSplit("Dinner", "90", alice, alice));

        String swapped = """
                {"version":0,"description":"Dinner","amount":"90","paidBy":%d,"splitType":"SHARES",
                 "participants":[{"userId":%d,"value":"2"},{"userId":%d,"value":"1"}]}"""
                .formatted(alice.id().value(), bob.id().value(), alice.id().value());
        mvc.perform(as(alice, put(expenses() + "/" + id)).content(swapped))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shares[0].userId").value(bob.id().value()))
                .andExpect(jsonPath("$.shares[0].amount").value("60.00"))
                .andExpect(jsonPath("$.shares[1].userId").value(alice.id().value()))
                .andExpect(jsonPath("$.shares[1].amount").value("30.00"));

        assertThat(jdbc.queryForObject("select count(*) from expense_shares where expense_id = ?",
                Integer.class, id)).isEqualTo(2);
    }

    // --- deleting -----------------------------------------------------------------------

    @Test
    @DisplayName("a deleted expense disappears from reads but its row is kept")
    void softDeletes() throws Exception {
        long id = addExpense(alice, equalSplit("Dinner", "100", alice, alice, bob));

        mvc.perform(as(bob, delete(expenses() + "/" + id))).andExpect(status().isNoContent());

        mvc.perform(as(alice, get(expenses() + "/" + id))).andExpect(status().isNotFound());
        mvc.perform(as(alice, get(expenses()))).andExpect(jsonPath("$.items.length()").value(0));
        assertThat(jdbc.queryForObject("select deleted_at is not null from expenses where id = ?",
                Boolean.class, id)).isTrue();
    }

    // --- listing ------------------------------------------------------------------------

    @Test
    @DisplayName("the list pages newest first and a cursor carries on without gaps, even after an insert")
    void pagesByCursor() throws Exception {
        long first = addExpense(alice, equalSplit("One", "1", alice, alice));
        long second = addExpense(alice, equalSplit("Two", "2", alice, alice));
        long third = addExpense(alice, equalSplit("Three", "3", alice, alice));

        String page1 = mvc.perform(as(bob, get(expenses()).param("limit", "2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(third))
                .andExpect(jsonPath("$.items[1].id").value(second))
                .andReturn().getResponse().getContentAsString();
        String cursor = JsonPath.read(page1, "$.nextCursor");

        addExpense(bob, equalSplit("Four", "4", bob, bob));

        String page2 = mvc.perform(as(bob, get(expenses()).param("limit", "2").param("after", cursor)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(page2, "$.items[*].id");
        assertThat(ids).extracting(Number::longValue).containsExactly(first);
        assertThat((Object) JsonPath.read(page2, "$.nextCursor")).isNull();
    }

    @Test
    @DisplayName("a limit outside 1 to 100, or a cursor the server did not issue, is a 400")
    void rejectsBadPaging() throws Exception {
        mvc.perform(as(alice, get(expenses()).param("limit", "0"))).andExpect(status().isBadRequest());
        mvc.perform(as(alice, get(expenses()).param("limit", "101"))).andExpect(status().isBadRequest());
        mvc.perform(as(alice, get(expenses()).param("after", "garbage!"))).andExpect(status().isBadRequest());
    }
}
