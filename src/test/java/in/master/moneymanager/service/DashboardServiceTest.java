package in.master.moneymanager.service;

import in.master.moneymanager.dto.ExpenseDTO;
import in.master.moneymanager.dto.IncomeDTO;
import in.master.moneymanager.dto.RecentTransactionDTO;
import in.master.moneymanager.entity.ProfileEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock private IncomeService incomeService;
    @Mock private ExpenseService expenseService;
    @Mock private ProfileService profileService;
    @InjectMocks private DashboardService dashboardService;

    private ProfileEntity profile;

    @BeforeEach
    void setUp() {
        profile = ProfileEntity.builder().id(1L).email("test@example.com").build();
        when(profileService.getCurrentProfile()).thenReturn(profile);
    }

    @Test
    void dashboardShouldCalculateBalanceAndRecentTransactions() {
        IncomeDTO income = IncomeDTO.builder().id(1L).name("Salary").amount(new BigDecimal("5000"))
                .date(LocalDate.of(2026, 12, 5)).createdAt(LocalDateTime.now()).build();
        ExpenseDTO expense = ExpenseDTO.builder().id(2L).name("Rent").amount(new BigDecimal("1500"))
                .date(LocalDate.of(2026, 12, 6)).createdAt(LocalDateTime.now()).build();
        when(incomeService.getLatest5IncomesForProfile(1L)).thenReturn(List.of(income));
        when(expenseService.getLatest5ExpensesForProfile(1L)).thenReturn(List.of(expense));
        when(incomeService.getTotalIncomeForProfile(1L)).thenReturn(new BigDecimal("5000"));
        when(expenseService.getTotalExpenseForProfile(1L)).thenReturn(new BigDecimal("1500"));

        Map<String, Object> result = dashboardService.getDashboardData();

        assertEquals(new BigDecimal("3500"), result.get("totalBalance"));
        assertEquals(new BigDecimal("5000"), result.get("totalIncome"));
        assertEquals(new BigDecimal("1500"), result.get("totalExpense"));
        assertEquals(1, ((List<?>) result.get("recent5Incomes")).size());
        assertEquals(1, ((List<?>) result.get("recent5Expenses")).size());

        @SuppressWarnings("unchecked")
        List<RecentTransactionDTO> transactions = (List<RecentTransactionDTO>) result.get("recentTransactions");
        assertEquals(2, transactions.size());
        assertEquals("expense", transactions.get(0).getType());
    }

    @Test
    void dashboardShouldHandleEmptyTransactionsAndZeroTotals() {
        when(incomeService.getLatest5IncomesForProfile(1L)).thenReturn(List.of());
        when(expenseService.getLatest5ExpensesForProfile(1L)).thenReturn(List.of());
        when(incomeService.getTotalIncomeForProfile(1L)).thenReturn(BigDecimal.ZERO);
        when(expenseService.getTotalExpenseForProfile(1L)).thenReturn(BigDecimal.ZERO);

        Map<String, Object> result = dashboardService.getDashboardData();

        assertEquals(BigDecimal.ZERO, result.get("totalBalance"));
        assertTrue(((List<?>) result.get("recentTransactions")).isEmpty());
    }

    @Test
    void dashboardShouldSortSameDayTransactionsByCreatedTime() {
        LocalDate date = LocalDate.of(2026, 12, 6);
        IncomeDTO older = IncomeDTO.builder().id(1L).name("Older")
                .amount(BigDecimal.ONE).date(date).createdAt(LocalDateTime.of(2026, 12, 6, 9, 0)).build();
        ExpenseDTO newer = ExpenseDTO.builder().id(2L).name("Newer")
                .amount(BigDecimal.ONE).date(date).createdAt(LocalDateTime.of(2026, 12, 6, 10, 0)).build();
        when(incomeService.getLatest5IncomesForProfile(1L)).thenReturn(List.of(older));
        when(expenseService.getLatest5ExpensesForProfile(1L)).thenReturn(List.of(newer));
        when(incomeService.getTotalIncomeForProfile(1L)).thenReturn(BigDecimal.ONE);
        when(expenseService.getTotalExpenseForProfile(1L)).thenReturn(BigDecimal.ONE);

        @SuppressWarnings("unchecked")
        List<RecentTransactionDTO> transactions =
                (List<RecentTransactionDTO>) dashboardService.getDashboardData().get("recentTransactions");

        assertEquals("expense", transactions.get(0).getType());
    }
}
