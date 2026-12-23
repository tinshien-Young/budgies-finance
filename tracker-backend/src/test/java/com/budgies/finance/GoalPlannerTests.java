package com.budgies.finance;

import com.budgies.finance.account.model.*;
import com.budgies.finance.account.repository.AccountRepository;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.auth.repository.UserRepository;
import com.budgies.finance.goal.model.Goal;
import com.budgies.finance.goal.repository.GoalRepository;
import com.budgies.finance.goal.planning.*;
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
class GoalPlannerTests {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired AccountRepository accounts;
    @Autowired GoalRepository goals;
    @Autowired FinancialTransactionRepository transactions;
    @Autowired GoalPlanContextService context;
    @MockitoBean GoalLlmClient llm;

    @Test
    void scopesSpendingByUserCurrencyAndDateAndKeepsMathOnServer() throws Exception {
        var user = user();
        var goal = goals.save(new Goal(user, "Private goal name", new BigDecimal("800"), LocalDate.now().plusDays(14)));
        goal.contribute(new BigDecimal("100"));
        var aud = account(user, "AUD");
        transaction(aud, "900", LocalDate.now());
        transaction(aud, "-300", LocalDate.now().minusDays(89));
        transaction(aud, "-9000", LocalDate.now().minusDays(90));
        transaction(aud, "-9000", LocalDate.now().plusDays(1));
        transaction(account(user, "USD"), "-9000", LocalDate.now());
        transaction(account(user(), "AUD"), "-9000", LocalDate.now());
        when(llm.generate(any(), any())).thenReturn(advice());

        mvc.perform(post("/api/goals/{id}/plan", goal.getId()).session(session(user))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"currency\":\"AUD\",\"preferences\":\"Keep groceries unchanged\"}"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.facts.remainingAmount").value(700))
                .andExpect(jsonPath("$.facts.weeklyTarget").value(350))
                .andExpect(jsonPath("$.facts.averageMonthlyIncome").value(300))
                .andExpect(jsonPath("$.facts.averageMonthlyExpenses").value(100))
                .andExpect(jsonPath("$.facts.transactionCount").value(2))
                .andExpect(jsonPath("$.facts.categories[0].category").value("Uncategorized"))
                .andExpect(jsonPath("$.advice.summary").value("A practical plan."));
        var facts = ArgumentCaptor.forClass(GoalPlanContext.class);
        verify(llm).generate(facts.capture(), eq("Keep groceries unchanged"));
        assertThat(facts.getValue().toString()).doesNotContain("Private goal name", "Secret merchant", user.getEmail());
        assertThat(goal.getCurrentAmount()).isEqualByComparingTo("100");
    }

    @Test
    void refusesUnauthenticatedAndOtherUsersGoalsBeforeCallingProvider() throws Exception {
        var owner = user();
        var goal = goals.save(new Goal(owner, "Goal", BigDecimal.TEN, LocalDate.now().plusDays(7)));
        mvc.perform(post("/api/goals/{id}/plan", goal.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currency\":\"AUD\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/goals/{id}/plan", goal.getId()).session(session(user())).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currency\":\"AUD\"}")).andExpect(status().isNotFound());
        verifyNoInteractions(llm);
    }

    @Test
    void validatesInputsAndRejectsCompletedGoals() throws Exception {
        var user = user();
        var goal = goals.save(new Goal(user, "Goal", BigDecimal.TEN, LocalDate.now()));
        mvc.perform(post("/api/goals/{id}/plan", goal.getId()).session(session(user)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currency\":\"invalid\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/goals/{id}/plan", goal.getId()).session(session(user)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currency\":\"AUD\",\"preferences\":\"" + "a".repeat(501) + "\"}")).andExpect(status().isBadRequest());
        goal.contribute(BigDecimal.TEN);
        mvc.perform(post("/api/goals/{id}/plan", goal.getId()).session(session(user)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currency\":\"AUD\"}")).andExpect(status().isConflict());
        verifyNoInteractions(llm);
    }

    @Test
    void handlesEmptyHistoryAndExpiredDeadlinesWithoutInventingWeeklyTarget() {
        var user = user();
        for (var date : List.of(LocalDate.now(), LocalDate.now().minusDays(1))) {
            var goal = goals.save(new Goal(user, "Goal", BigDecimal.TEN, date));
            var facts = context.build(user.getId(), goal.getId(), "AUD");
            assertThat(facts.weeklyTarget()).isNull();
            assertThat(facts.transactionCount()).isZero();
            assertThat(facts.averageMonthlyIncome()).isEqualByComparingTo("0");
            assertThat(facts.limitations()).anyMatch(text -> text.contains("No transactions"));
        }
    }

    @Test
    void throttlesRepeatedRequestsForSameUser() throws Exception {
        var user = user();
        var goal = goals.save(new Goal(user, "Goal", BigDecimal.TEN, LocalDate.now().plusDays(7)));
        when(llm.generate(any(), any())).thenReturn(advice());
        var session = session(user);
        mvc.perform(post("/api/goals/{id}/plan", goal.getId()).session(session).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currency\":\"AUD\"}")).andExpect(status().isOk());
        mvc.perform(post("/api/goals/{id}/plan", goal.getId()).session(session).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currency\":\"AUD\"}")).andExpect(status().isTooManyRequests());
        verify(llm, times(1)).generate(any(), any());
    }

    private User user() { return users.save(new User(UUID.randomUUID() + "@example.test", "unused-test-hash", "Test User")); }
    private Account account(User user, String currency) { return accounts.save(new Account(user, UUID.randomUUID().toString(), AccountType.MANUAL, currency)); }
    private void transaction(Account account, String amount, LocalDate date) {
        transactions.save(new FinancialTransaction(account, null, new BigDecimal(amount), "Secret merchant", date, TransactionSource.MANUAL));
    }
    private MockHttpSession session(User user) {
        var session = new MockHttpSession();
        session.setAttribute("userId", user.getId());
        return session;
    }
    private GoalPlanResponse.Advice advice() {
        return new GoalPlanResponse.Advice("A practical plan.", List.of("Review discretionary spending."), List.of("Records may be incomplete."));
    }
}
