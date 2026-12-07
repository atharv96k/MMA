package in.master.moneymanager.service;

import in.master.moneymanager.dto.IncomeDTO;
import in.master.moneymanager.entity.CategoryEntity;
import in.master.moneymanager.entity.IncomeEntity;
import in.master.moneymanager.entity.ProfileEntity;
import in.master.moneymanager.exception.ResourceNotFoundException;
import in.master.moneymanager.exception.UnauthorizedActionException;
import in.master.moneymanager.repository.CategoryRepository;
import in.master.moneymanager.repository.IncomeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IncomeServiceTest {

    @Mock private IncomeRepository incomeRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private ProfileService profileService;
    @InjectMocks private IncomeService incomeService;

    private ProfileEntity profile;
    private CategoryEntity category;

    @BeforeEach
    void setUp() {
        profile = ProfileEntity.builder().id(1L).email("user@test.com").build();
        category = CategoryEntity.builder().id(5L).name("Salary").profile(profile).build();
    }

    @Test
    void addIncomeShouldSaveValidIncome() {
        IncomeDTO dto = IncomeDTO.builder().name("Salary").amount(new BigDecimal("50000"))
                .categoryId(5L).date(LocalDate.now()).build();
        IncomeEntity saved = IncomeEntity.builder().id(20L).name("Salary").amount(dto.getAmount())
                .category(category).profile(profile).date(dto.getDate()).build();
        when(profileService.getCurrentProfile()).thenReturn(profile);
        when(categoryRepository.findByIdAndProfileId(5L, 1L)).thenReturn(Optional.of(category));
        when(incomeRepository.save(any(IncomeEntity.class))).thenReturn(saved);

        IncomeDTO result = incomeService.addIncome(dto);

        assertEquals("Salary", result.getName());
        assertEquals(new BigDecimal("50000"), result.getAmount());
    }

    @Test
    void addIncomeShouldRejectMissingCategory() {
        when(profileService.getCurrentProfile()).thenReturn(profile);
        when(categoryRepository.findByIdAndProfileId(99L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> incomeService.addIncome(IncomeDTO.builder().categoryId(99L).build()));
        verify(incomeRepository, never()).save(any());
    }

    @Test
    void deleteIncomeShouldDeleteOwnedIncome() {
        IncomeEntity income = IncomeEntity.builder().id(20L).profile(profile).build();
        when(profileService.getCurrentProfile()).thenReturn(profile);
        when(incomeRepository.findById(20L)).thenReturn(Optional.of(income));

        incomeService.deleteIncome(20L);

        verify(incomeRepository).delete(income);
    }

    @Test
    void deleteIncomeShouldRejectAnotherUsersIncome() {
        ProfileEntity other = ProfileEntity.builder().id(2L).build();
        IncomeEntity income = IncomeEntity.builder().id(20L).profile(other).build();
        when(profileService.getCurrentProfile()).thenReturn(profile);
        when(incomeRepository.findById(20L)).thenReturn(Optional.of(income));

        assertThrows(UnauthorizedActionException.class, () -> incomeService.deleteIncome(20L));
        verify(incomeRepository, never()).delete(any());
    }

    @Test
    void deleteIncomeShouldRejectMissingIncome() {
        when(profileService.getCurrentProfile()).thenReturn(profile);
        when(incomeRepository.findById(20L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> incomeService.deleteIncome(20L));
    }

    @Test
    void getTotalIncomeShouldReturnZeroForNullRepositoryResult() {
        when(incomeRepository.findTotalExpenseByProfileId(1L)).thenReturn(null);

        assertEquals(BigDecimal.ZERO, incomeService.getTotalIncomeForProfile(1L));
    }

    @Test
    void getLatestIncomesShouldMapRepositoryRows() {
        IncomeEntity income = IncomeEntity.builder().id(20L).name("Salary").amount(new BigDecimal("50000"))
                .category(category).profile(profile).date(LocalDate.now()).build();
        when(incomeRepository.findTop5ByProfileIdOrderByDateDesc(1L)).thenReturn(List.of(income));

        List<IncomeDTO> result = incomeService.getLatest5IncomesForProfile(1L);

        assertEquals(1, result.size());
        assertEquals("Salary", result.get(0).getName());
    }

    @Test
    void getAllIncomesShouldIncludeHistoricalRecords() {
        IncomeEntity current = IncomeEntity.builder().id(20L).name("Salary")
                .amount(new BigDecimal("50000")).profile(profile).date(LocalDate.now()).build();
        IncomeEntity historical = IncomeEntity.builder().id(21L).name("Project payment")
                .amount(new BigDecimal("18000")).profile(profile).date(LocalDate.now().minusMonths(1)).build();
        when(profileService.getCurrentProfile()).thenReturn(profile);
        when(incomeRepository.findByProfileIdOrderByDateDesc(1L)).thenReturn(List.of(current, historical));

        List<IncomeDTO> result = incomeService.getAllIncomesForCurrentUser();

        assertEquals(2, result.size());
        assertEquals("Salary", result.get(0).getName());
        assertEquals("Project payment", result.get(1).getName());
    }

    @Test
    void filterIncomesShouldPassProfileAndFilterParameters() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 1, 31);
        Sort sort = Sort.by(Sort.Direction.DESC, "date");
        when(profileService.getCurrentProfile()).thenReturn(profile);
        when(incomeRepository.findByProfileIdAndDateBetweenAndNameContainingIgnoreCase(1L, start, end, "salary", sort))
                .thenReturn(List.of());

        assertTrue(incomeService.filterIncomes(start, end, "salary", sort).isEmpty());
    }
}
