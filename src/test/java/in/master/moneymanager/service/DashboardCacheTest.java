package in.master.moneymanager.service;

import in.master.moneymanager.dto.CategoryDTO;
import in.master.moneymanager.dto.ExpenseDTO;
import in.master.moneymanager.dto.IncomeDTO;
import in.master.moneymanager.entity.CategoryEntity;
import in.master.moneymanager.entity.ProfileEntity;
import in.master.moneymanager.repository.CategoryRepository;
import in.master.moneymanager.repository.ExpenseRepository;
import in.master.moneymanager.repository.IncomeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DashboardCacheTest {

    private AnnotationConfigApplicationContext context;
    private DashboardService dashboardService;
    private IncomeService incomeService;
    private CategoryService categoryService;
    private ProfileService profileService;
    private IncomeRepository incomeRepository;
    private ExpenseRepository expenseRepository;
    private CategoryRepository categoryRepository;
    private ExpenseService expenseService;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(CacheTestConfiguration.class);
        dashboardService = context.getBean(DashboardService.class);
        incomeService = context.getBean(IncomeService.class);
        categoryService = context.getBean(CategoryService.class);
        profileService = context.getBean(ProfileService.class);
        incomeRepository = context.getBean(IncomeRepository.class);
        expenseRepository = context.getBean(ExpenseRepository.class);
        categoryRepository = context.getBean(CategoryRepository.class);
        expenseService = context.getBean(ExpenseService.class);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice@example.com", "unused"));

        when(profileService.getCurrentProfile()).thenAnswer(invocation -> {
            String email = SecurityContextHolder.getContext().getAuthentication().getName();
            return ProfileEntity.builder().id(email.startsWith("bob") ? 2L : 1L).email(email).build();
        });
        when(incomeRepository.findTop5ByProfileIdOrderByDateDesc(anyLong())).thenReturn(List.of());
        when(expenseRepository.findTop5ByProfileIdOrderByDateDesc(anyLong())).thenReturn(List.of());
        when(incomeRepository.findTotalExpenseByProfileId(anyLong())).thenReturn(BigDecimal.TEN);
        when(expenseRepository.findTotalExpenseByProfileId(anyLong())).thenReturn(BigDecimal.ZERO);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        context.close();
    }

    @Test
    void dashboardCacheIsScopedToAuthenticatedUser() {
        dashboardService.getDashboardData();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("bob@example.com", "unused"));
        dashboardService.getDashboardData();

        verify(incomeRepository).findTotalExpenseByProfileId(1L);
        verify(incomeRepository).findTotalExpenseByProfileId(2L);
    }

    @Test
    void incomeCreationEvictsOnlyTheCurrentUsersDashboard() {
        when(incomeRepository.findTotalExpenseByProfileId(1L))
                .thenReturn(BigDecimal.TEN, new BigDecimal("25"));
        dashboardService.getDashboardData();
        assertEquals(BigDecimal.TEN, dashboardService.getDashboardData().get("totalIncome"));

        ProfileEntity profile = ProfileEntity.builder().id(1L).email("alice@example.com").build();
        CategoryEntity category = CategoryEntity.builder().id(10L).name("Salary").profile(profile).build();
        when(categoryRepository.findByIdAndProfileId(10L, 1L)).thenReturn(Optional.of(category));
        when(incomeRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        incomeService.addIncome(IncomeDTO.builder().name("Bonus").amount(BigDecimal.ONE).categoryId(10L).build());

        assertEquals(new BigDecimal("25"), dashboardService.getDashboardData().get("totalIncome"));
        verify(incomeRepository, times(2)).findTotalExpenseByProfileId(1L);
    }

    @Test
    void categoryUpdateEvictsDashboardDataForTheCurrentUser() {
        dashboardService.getDashboardData();
        ProfileEntity profile = ProfileEntity.builder().id(1L).email("alice@example.com").build();
        CategoryEntity category = CategoryEntity.builder().id(10L).name("Old").profile(profile).build();
        when(categoryRepository.findByIdAndProfileId(10L, 1L)).thenReturn(Optional.of(category));
        when(categoryRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        categoryService.updateCategory(10L, CategoryDTO.builder().name("Updated").icon("wallet").build());
        dashboardService.getDashboardData();

        verify(incomeRepository, times(2)).findTop5ByProfileIdOrderByDateDesc(1L);
    }

    @Test
    void categoryMutationsEvictOnlyCurrentUsersCategoryKeysAndAffectedType() {
        when(categoryRepository.findByProfileId(anyLong())).thenReturn(List.of());
        when(categoryRepository.findByTypeAndProfileId(anyString(), anyLong())).thenReturn(List.of());
        when(categoryRepository.existsByNameAndProfileId("New category", 1L)).thenReturn(false);
        when(categoryRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        categoryService.getCategoriesForCurrentUser();
        categoryService.getCategoriesByTypeForCurrentUser("income");
        categoryService.getCategoriesByTypeForCurrentUser("expense");

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("bob@example.com", "unused"));
        categoryService.getCategoriesForCurrentUser();
        categoryService.getCategoriesByTypeForCurrentUser("income");

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice@example.com", "unused"));
        categoryService.saveCategory(CategoryDTO.builder()
                .name("New category")
                .type("expense")
                .build());
        categoryService.getCategoriesForCurrentUser();
        categoryService.getCategoriesByTypeForCurrentUser("income");
        categoryService.getCategoriesByTypeForCurrentUser("expense");

        ProfileEntity profile = ProfileEntity.builder().id(1L).email("alice@example.com").build();
        CategoryEntity category = CategoryEntity.builder()
                .id(10L)
                .name("Old name")
                .type("income")
                .profile(profile)
                .build();
        when(categoryRepository.findByIdAndProfileId(10L, 1L)).thenReturn(Optional.of(category));
        categoryService.updateCategory(10L, CategoryDTO.builder().name("Updated name").build());
        categoryService.getCategoriesForCurrentUser();
        categoryService.getCategoriesByTypeForCurrentUser("income");
        categoryService.getCategoriesByTypeForCurrentUser("expense");

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("bob@example.com", "unused"));
        categoryService.getCategoriesForCurrentUser();
        categoryService.getCategoriesByTypeForCurrentUser("income");

        verify(categoryRepository, times(3)).findByProfileId(1L);
        verify(categoryRepository, times(1)).findByProfileId(2L);
        verify(categoryRepository, times(2)).findByTypeAndProfileId("income", 1L);
        verify(categoryRepository, times(2)).findByTypeAndProfileId("expense", 1L);
        verify(categoryRepository, times(1)).findByTypeAndProfileId("income", 2L);
    }

    @Test
    void expenseCreationEvictsTheCurrentUsersDashboard() {
        when(expenseRepository.findTotalExpenseByProfileId(1L))
                .thenReturn(BigDecimal.ZERO, new BigDecimal("7"));
        dashboardService.getDashboardData();
        assertEquals(BigDecimal.ZERO, dashboardService.getDashboardData().get("totalExpense"));

        ProfileEntity profile = ProfileEntity.builder().id(1L).email("alice@example.com").build();
        CategoryEntity category = CategoryEntity.builder().id(20L).name("Food").profile(profile).build();
        when(categoryRepository.findByIdAndProfileId(20L, 1L)).thenReturn(Optional.of(category));
        when(expenseRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        expenseService.addExpense(ExpenseDTO.builder().name("Lunch").amount(BigDecimal.ONE).categoryId(20L).build());

        assertEquals(new BigDecimal("7"), dashboardService.getDashboardData().get("totalExpense"));
        verify(expenseRepository, times(2)).findTotalExpenseByProfileId(1L);
    }

    @Configuration
    @EnableCaching
    static class CacheTestConfiguration {

        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager("dashboard", "categories", "categories-by-type");
        }

        @Bean
        ProfileService profileService() {
            return mock(ProfileService.class);
        }

        @Bean
        IncomeRepository incomeRepository() {
            return mock(IncomeRepository.class);
        }

        @Bean
        CategoryRepository categoryRepository() {
            return mock(CategoryRepository.class);
        }

        @Bean
        ExpenseRepository expenseRepository() {
            return mock(ExpenseRepository.class);
        }

        @Bean
        ExpenseService expenseService(CategoryRepository categoryRepository, ExpenseRepository expenseRepository,
                                      ProfileService profileService) {
            return new ExpenseService(categoryRepository, expenseRepository, profileService);
        }

        @Bean
        IncomeService incomeService(CategoryRepository categoryRepository, IncomeRepository incomeRepository,
                                    ProfileService profileService) {
            return new IncomeService(categoryRepository, incomeRepository, profileService);
        }

        @Bean
        CategoryService categoryService(ProfileService profileService, CategoryRepository categoryRepository) {
            return new CategoryService(profileService, categoryRepository);
        }

        @Bean
        DashboardService dashboardService(IncomeService incomeService, ExpenseService expenseService,
                                          ProfileService profileService) {
            return new DashboardService(incomeService, expenseService, profileService);
        }
    }
}
