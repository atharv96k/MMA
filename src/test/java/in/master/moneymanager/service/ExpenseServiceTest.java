package in.master.moneymanager.service;

import in.master.moneymanager.dto.ExpenseDTO;
import in.master.moneymanager.entity.CategoryEntity;
import in.master.moneymanager.entity.ExpenseEntity;
import in.master.moneymanager.entity.ProfileEntity;
import in.master.moneymanager.exception.ResourceNotFoundException;
import in.master.moneymanager.exception.UnauthorizedActionException;
import in.master.moneymanager.repository.CategoryRepository;
import in.master.moneymanager.repository.ExpenseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProfileService profileService;

    @InjectMocks
    private ExpenseService expenseService;

    private ProfileEntity profile;
    private CategoryEntity category;
    private ExpenseEntity expense;

    @BeforeEach
    void setUp() {
        profile = ProfileEntity.builder()
                .id(1L)
                .fullName("Atharv")
                .email("atharv@test.com")
                .build();

        category = CategoryEntity.builder()
                .id(1L)
                .name("Food")
                .build();

        expense = ExpenseEntity.builder()
                .id(1L)
                .name("Lunch")
                .amount(new BigDecimal("250.00"))
                .date(LocalDate.now())
                .profile(profile)
                .category(category)
                .build();
    }

    // Test 1 — Add expense successfully
    @Test
    void addExpense_ShouldReturnExpenseDTO_WhenValidInput() {
        ExpenseDTO dto = ExpenseDTO.builder()
                .name("Lunch")
                .amount(new BigDecimal("250.00"))
                .categoryId(1L)
                .date(LocalDate.now())
                .build();

        when(profileService.getCurrentProfile()).thenReturn(profile);
        when(categoryRepository.findByIdAndProfileId(1L, 1L)).thenReturn(Optional.of(category));
        when(expenseRepository.save(any(ExpenseEntity.class))).thenReturn(expense);

        ExpenseDTO result = expenseService.addExpense(dto);

        assertNotNull(result);
        assertEquals("Lunch", result.getName());
        assertEquals(new BigDecimal("250.00"), result.getAmount());
        verify(expenseRepository, times(1)).save(any(ExpenseEntity.class));
    }

    // Test 2 — Category not found throws exception
    @Test
    void addExpense_ShouldThrowException_WhenCategoryNotFound() {
        ExpenseDTO dto = ExpenseDTO.builder()
                .name("Lunch")
                .amount(new BigDecimal("250.00"))
                .categoryId(99L)
                .build();

        when(profileService.getCurrentProfile()).thenReturn(profile);
        when(categoryRepository.findByIdAndProfileId(99L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> expenseService.addExpense(dto));

        verify(expenseRepository, never()).save(any());
    }

    // Test 3 — Delete expense successfully
    @Test
    void deleteExpense_ShouldDelete_WhenOwnerDeletes() {
        when(profileService.getCurrentProfile()).thenReturn(profile);
        when(expenseRepository.findById(1L)).thenReturn(Optional.of(expense));

        expenseService.deleteExpense(1L);

        verify(expenseRepository, times(1)).delete(expense);
    }

    // Test 4 — Unauthorized delete throws exception
    @Test
    void deleteExpense_ShouldThrowException_WhenNotOwner() {
        ProfileEntity otherProfile = ProfileEntity.builder()
                .id(2L)
                .email("other@test.com")
                .build();

        when(profileService.getCurrentProfile()).thenReturn(otherProfile);
        when(expenseRepository.findById(1L)).thenReturn(Optional.of(expense));

        assertThrows(UnauthorizedActionException.class,
                () -> expenseService.deleteExpense(1L));

        verify(expenseRepository, never()).delete(any());
    }

    // Test 5 — Get total expense returns zero when null
    @Test
    void getTotalExpenseForProfile_ShouldReturnZero_WhenNoExpenses() {
        when(expenseRepository.findTotalExpenseByProfileId(1L)).thenReturn(null);

        BigDecimal result = expenseService.getTotalExpenseForProfile(1L);

        assertEquals(BigDecimal.ZERO, result);
    }

    // Test 6 — Get latest 5 expenses
    @Test
    void getLatest5ExpensesForProfile_ShouldReturnList() {
        when(expenseRepository.findTop5ByProfileIdOrderByDateDesc(1L))
                .thenReturn(List.of(expense));

        List<ExpenseDTO> result = expenseService.getLatest5ExpensesForProfile(1L);

        assertEquals(1, result.size());
        assertEquals("Lunch", result.get(0).getName());
    }

    // Test 7 — Get current month expenses
    @Test
    void getCurrentMonthExpenses_ShouldReturnList() {
        when(profileService.getCurrentProfile()).thenReturn(profile);
        when(expenseRepository.findByProfileIdAndDateBetween(
                eq(1L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(expense));

        List<ExpenseDTO> result = expenseService.getCurrentMonthExpensesForCurrentUser();

        assertFalse(result.isEmpty());
        assertEquals(1, result.size());
    }
}