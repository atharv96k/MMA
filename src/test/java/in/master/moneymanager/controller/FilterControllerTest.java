package in.master.moneymanager.controller;

import in.master.moneymanager.dto.FilterDTO;
import in.master.moneymanager.dto.IncomeDTO;
import in.master.moneymanager.service.ExpenseService;
import in.master.moneymanager.service.IncomeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FilterControllerTest {

    @Mock private IncomeService incomeService;
    @Mock private ExpenseService expenseService;
    @InjectMocks private FilterController filterController;

    @Test
    void filterIncomeShouldReturnIncomeList() {
        FilterDTO filter = new FilterDTO();
        filter.setType("income");
        filter.setStartDate(LocalDate.of(2026, 1, 1));
        filter.setEndDate(LocalDate.of(2026, 1, 31));
        filter.setKeyword("salary");
        filter.setSortField("date");
        filter.setSortOrder("desc");
        when(incomeService.filterIncomes(eq(filter.getStartDate()), eq(filter.getEndDate()), eq("salary"), any(Sort.class)))
                .thenReturn(List.of(IncomeDTO.builder().name("Salary").build()));

        ResponseEntity<?> result = filterController.filterTransactions(filter);

        assertEquals(200, result.getStatusCode().value());
        assertEquals(1, ((List<?>) result.getBody()).size());
        verify(expenseService, never()).filterExpenses(any(), any(), any(), any());
    }

    @Test
    void filterExpenseShouldReturnExpenseList() {
        FilterDTO filter = new FilterDTO();
        filter.setType("expense");
        when(expenseService.filterExpenses(any(LocalDate.class), any(LocalDate.class), eq(""), any(Sort.class)))
                .thenReturn(List.of());

        ResponseEntity<?> result = filterController.filterTransactions(filter);

        assertEquals(200, result.getStatusCode().value());
    }

    @Test
    void invalidTypeShouldReturnBadRequest() {
        FilterDTO filter = new FilterDTO();
        filter.setType("transfer");
        ResponseEntity<?> result = filterController.filterTransactions(filter);

        assertEquals(400, result.getStatusCode().value());
        assertEquals("Invalid type. Must be 'income' or 'expense'", result.getBody());
    }

    @Test
    void missingFiltersShouldUseSafeDefaults() {
        FilterDTO filter = new FilterDTO();
        filter.setType("income");
        when(incomeService.filterIncomes(eq(LocalDate.MIN), eq(LocalDate.now()), eq(""), any(Sort.class)))
                .thenReturn(List.of());

        ResponseEntity<?> result = filterController.filterTransactions(filter);

        assertEquals(200, result.getStatusCode().value());
        verify(incomeService).filterIncomes(eq(LocalDate.MIN), eq(LocalDate.now()), eq(""), any(Sort.class));
    }
}
