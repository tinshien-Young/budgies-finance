package com.budgies.finance;

import com.budgies.finance.account.model.*;
import com.budgies.finance.account.repository.AccountRepository;
import com.budgies.finance.assistant.*;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.auth.repository.UserRepository;
import com.budgies.finance.budget.model.*;
import com.budgies.finance.budget.repository.BudgetRepository;
import com.budgies.finance.goal.model.Goal;
import com.budgies.finance.goal.repository.GoalRepository;
import com.budgies.finance.transaction.model.*;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AssistantControllerTests {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired AccountRepository accounts;
    @Autowired GoalRepository goals;
    @Autowired BudgetRepository budgets;
    @Autowired FinancialTransactionRepository transactions;
    @MockitoBean AssistantLlmClient llm;

    @Test
    void usesOnlyOwnedMatchingCurrencyFactsAndDoesNotWrite() throws Exception {
        var user = user();
        var goal = goals.save(new Goal(user, "Holiday", new BigDecimal("1000"), LocalDate.now().plusDays(5)));
        goal.contribute(new BigDecimal("200"));
        var budget = budgets.save(new Budget(user, "October", new BigDecimal("500"), BudgetPeriod.monthly,
                LocalDate.now().withDayOfMonth(1), LocalDate.now().withDayOfMonth(1).plusMonths(1).minusDays(1)));
        transaction(account(user, "AUD"), "-90");
        transaction(account(user, "AUD"), "300");
        transaction(account(user, "USD"), "-9000");
        transaction(account(user(), "AUD"), "-9000");
        when(llm.answer(any(), any())).thenReturn(new AssistantResponse("Your finances", "Review the goal and budget.",
                List.of(), List.of(), List.of(), Instant.now()));

        mvc.perform(post("/api/assistant/ask").session(session(user)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"How is my goal?\",\"currency\":\"AUD\",\"goalId\":\"" + goal.getId()
                                + "\",\"budgetId\":\"" + budget.getId() + "\",\"history\":[]}"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.answer").value("Review the goal and budget."));
        var captured = ArgumentCaptor.forClass(AssistantFacts.class);
        verify(llm).answer(captured.capture(), any());
        var facts = captured.getValue();
        assertThat(facts.goals()).anyMatch(g -> g.name().equals("Holiday") && g.remainingAmount().compareTo(new BigDecimal("800")) == 0);
        assertThat(facts.budgets()).anyMatch(b -> b.name().equals("October"));
        assertThat(facts.transactionCount()).isEqualTo(2);
        assertThat(facts.averageMonthlyExpenses()).isEqualByComparingTo("30");
        assertThat(facts.toString()).doesNotContain("Secret merchant", user.getEmail(), "9000");
        assertThat(budgets.findById(budget.getId()).orElseThrow().getTotalAmount()).isEqualByComparingTo("500");
    }

    @Test
    void protectsSelectedResourcesAndRequiresAuthentication() throws Exception {
        var owner = user();
        var goal = goals.save(new Goal(owner, "Private", BigDecimal.TEN, LocalDate.now().plusDays(7)));
        var budget = budgets.save(new Budget(owner, "Private budget", BigDecimal.TEN, BudgetPeriod.monthly,
                LocalDate.now(), LocalDate.now().plusDays(30)));
        mvc.perform(post("/api/assistant/ask").contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"Hi\",\"currency\":\"AUD\",\"history\":[]}"))
                .andExpect(status().isUnauthorized());
        var other = session(user());
        for (String selected : List.of("\"goalId\":\"" + goal.getId() + "\"", "\"budgetId\":\"" + budget.getId() + "\"")) {
            mvc.perform(post("/api/assistant/ask").session(other).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"question\":\"Hi\",\"currency\":\"AUD\"," + selected + ",\"history\":[]}"))
                    .andExpect(status().isNotFound());
        }
        verifyNoInteractions(llm);
    }

    @Test
    void validatesInputAndLimitsRepeatedQuestions() throws Exception {
        var session = session(user());
        for (String invalid : List.of(
                "{\"question\":\" \",\"currency\":\"AUD\",\"history\":[]}",
                "{\"question\":\"Hi\",\"currency\":\"invalid\",\"history\":[]}",
                "{\"question\":\"Hi\",\"currency\":\"AUD\",\"history\":[{\"role\":\"user\",\"content\":\"\"}]}")) {
            mvc.perform(post("/api/assistant/ask").session(session).contentType(MediaType.APPLICATION_JSON).content(invalid))
                    .andExpect(status().isBadRequest());
        }
        when(llm.answer(any(), any())).thenReturn(new AssistantResponse("Hello", "Hello", List.of(), List.of(), List.of(), Instant.now()));
        String valid = "{\"question\":\"Hi\",\"currency\":\"AUD\",\"history\":[]}";
        mvc.perform(post("/api/assistant/ask").session(session).contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(status().isOk());
        mvc.perform(post("/api/assistant/ask").session(session).contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(status().isTooManyRequests());
        verify(llm, times(1)).answer(any(), any());
    }

    private User user() { return users.save(new User(UUID.randomUUID()+"@example.test", "unused", "Test")); }
    private Account account(User user, String currency) { return accounts.save(new Account(user, UUID.randomUUID().toString(), AccountType.MANUAL, currency)); }
    private void transaction(Account account, String amount) {
        transactions.save(new FinancialTransaction(account, null, new BigDecimal(amount), "Secret merchant", LocalDate.now(), TransactionSource.MANUAL));
    }
    private MockHttpSession session(User user) {
        var session = new MockHttpSession(); session.setAttribute("userId", user.getId()); return session;
    }
}
