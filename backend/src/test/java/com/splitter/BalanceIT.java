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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Balances, the settle-up plan, settlements and the leave guard, over HTTP against real MySQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class BalanceIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    private User asha;
    private User bharat;
    private User chetan;
    private User mallory;
    private long group;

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
        String token = JsonPath.read(invite, "$.token");
        for (User member : List.of(bharat, chetan)) {
            mvc.perform(as(member, post("/api/invites/" + token + "/accept"))).andExpect(status().isOk());
        }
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

    private long spend(User payer, String amount, User... participants) throws Exception {
        StringBuilder people = new StringBuilder();
        for (User p : participants) {
            people.append(people.isEmpty() ? "" : ",").append("{\"userId\":").append(id(p)).append('}');
        }
        String json = """
                {"description":"Spend","amount":"%s","paidBy":%d,"splitType":"EQUAL","participants":[%s]}"""
                .formatted(amount, id(payer), people);
        String body = mvc.perform(as(payer, post(path("/expenses"))).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long settle(User as, long from, long to, String amount) throws Exception {
        String body = mvc.perform(as(as, post(path("/settlements")))
                        .content("{\"fromUserId\":%d,\"toUserId\":%d,\"amount\":\"%s\"}".formatted(from, to, amount)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    // --- balances -----------------------------------------------------------------------

    @Test
    @DisplayName("the full loop: spend, read the plan, pay what it says, and everyone is at zero")
    void fullLoop() throws Exception {
        spend(asha, "300", asha, bharat, chetan);

        String result = mvc.perform(as(bharat, get(path("/balances"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balances[0].userId").value(id(asha)))
                .andExpect(jsonPath("$.balances[0].net").value("200.00"))
                .andExpect(jsonPath("$.balances[1].net").value("-100.00"))
                .andExpect(jsonPath("$.balances[2].net").value("-100.00"))
                .andExpect(jsonPath("$.balances[0].member").value(true))
                .andExpect(jsonPath("$.payments.length()").value(2))
                .andExpect(jsonPath("$.payments[0].toUserId").value(id(asha)))
                .andExpect(jsonPath("$.payments[0].amount").value("100.00"))
                .andReturn().getResponse().getContentAsString();

        List<Map<String, Object>> payments = JsonPath.read(result, "$.payments");
        for (Map<String, Object> payment : payments) {
            settle(chetan, ((Number) payment.get("fromUserId")).longValue(),
                    ((Number) payment.get("toUserId")).longValue(), (String) payment.get("amount"));
        }

        mvc.perform(as(asha, get(path("/balances"))))
                .andExpect(jsonPath("$.balances[*].net", org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is("0.00"))))
                .andExpect(jsonPath("$.payments.length()").value(0));
        mvc.perform(as(asha, get(path("/settlements"))))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].recordedBy").value(id(chetan)));
    }

    @Test
    @DisplayName("deleting an expense or a settlement changes the balances straight away")
    void deletesCount() throws Exception {
        long expense = spend(asha, "100", asha, bharat);
        long settlement = settle(bharat, id(bharat), id(asha), "50");
        mvc.perform(as(asha, get(path("/balances")))).andExpect(jsonPath("$.payments.length()").value(0));

        mvc.perform(as(asha, delete(path("/settlements/" + settlement)))).andExpect(status().isNoContent());
        mvc.perform(as(asha, get(path("/balances"))))
                .andExpect(jsonPath("$.payments[0].fromUserId").value(id(bharat)))
                .andExpect(jsonPath("$.payments[0].amount").value("50.00"));

        mvc.perform(as(asha, delete(path("/expenses/" + expense)))).andExpect(status().isNoContent());
        mvc.perform(as(asha, get(path("/balances")))).andExpect(jsonPath("$.payments.length()").value(0));
    }

    @Test
    @DisplayName("overpaying flips the direction rather than being refused")
    void overpaying() throws Exception {
        spend(asha, "100", asha, bharat);
        settle(bharat, id(bharat), id(asha), "80");

        mvc.perform(as(asha, get(path("/balances"))))
                .andExpect(jsonPath("$.payments[0].fromUserId").value(id(asha)))
                .andExpect(jsonPath("$.payments[0].toUserId").value(id(bharat)))
                .andExpect(jsonPath("$.payments[0].amount").value("30.00"));
    }

    // --- the leave guard ----------------------------------------------------------------

    @Test
    @DisplayName("a member who owes money cannot leave until they settle, and is told how much")
    void guardOnLeave() throws Exception {
        spend(asha, "100", asha, bharat);

        mvc.perform(as(bharat, delete(path("/members/me"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("still owes ₹50.00")));

        settle(bharat, id(bharat), id(asha), "50");
        mvc.perform(as(bharat, delete(path("/members/me")))).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("the creator cannot remove someone who is still owed money")
    void guardOnRemove() throws Exception {
        spend(chetan, "100", asha, chetan);

        mvc.perform(as(asha, delete(path("/members/" + id(chetan)))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("is still owed ₹50.00")));
    }

    // --- access and validation ----------------------------------------------------------

    @Test
    @DisplayName("an outsider gets 404 on balances and settlements")
    void outsiders() throws Exception {
        mvc.perform(as(mallory, get(path("/balances")))).andExpect(status().isNotFound());
        mvc.perform(as(mallory, get(path("/settlements")))).andExpect(status().isNotFound());
        mvc.perform(as(mallory, post(path("/settlements")))
                        .content("{\"fromUserId\":%d,\"toUserId\":%d,\"amount\":\"1\"}".formatted(id(mallory), id(asha))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("settling with someone outside the group, with yourself, or for nothing is a 400")
    void invalidSettlements() throws Exception {
        mvc.perform(as(asha, post(path("/settlements")))
                        .content("{\"fromUserId\":%d,\"toUserId\":%d,\"amount\":\"1\"}".formatted(id(mallory), id(asha))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("not a member")));
        mvc.perform(as(asha, post(path("/settlements")))
                        .content("{\"fromUserId\":%d,\"toUserId\":%d,\"amount\":\"1\"}".formatted(id(asha), id(asha))))
                .andExpect(status().isBadRequest());
        mvc.perform(as(asha, post(path("/settlements")))
                        .content("{\"fromUserId\":%d,\"toUserId\":%d,\"amount\":\"0\"}".formatted(id(bharat), id(asha))))
                .andExpect(status().isBadRequest());
    }
}
