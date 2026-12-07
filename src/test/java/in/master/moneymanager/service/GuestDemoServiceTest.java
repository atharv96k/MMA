package in.master.moneymanager.service;

import in.master.moneymanager.entity.CategoryEntity;
import in.master.moneymanager.entity.ProfileEntity;
import in.master.moneymanager.repository.CategoryRepository;
import in.master.moneymanager.repository.ExpenseRepository;
import in.master.moneymanager.repository.IncomeRepository;
import in.master.moneymanager.repository.ProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GuestDemoServiceTest {

    @Mock private ProfileRepository profileRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private IncomeRepository incomeRepository;
    @Mock private ExpenseRepository expenseRepository;
    @InjectMocks private GuestDemoService guestDemoService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(guestDemoService, "cleanupHours", 24L);
    }

    @Test
    void seedDemoDataShouldCreateCategoriesAndTransactions() {
        ProfileEntity guest = ProfileEntity.builder().id(99L).isGuest(true).build();
        when(categoryRepository.save(any(CategoryEntity.class))).thenAnswer(invocation -> {
            CategoryEntity category = invocation.getArgument(0);
            category.setId(1L);
            return category;
        });

        guestDemoService.seedDemoData(guest);

        verify(categoryRepository, times(5)).save(any(CategoryEntity.class));
        verify(incomeRepository).saveAll(anyList());
        verify(expenseRepository).saveAll(anyList());
    }

    @Test
    void cleanupShouldDeleteExpiredGuestDataInDependencyOrder() {
        ProfileEntity guest = ProfileEntity.builder().id(99L).isGuest(true).build();
        when(profileRepository.findByIsGuestTrueAndCreatedAtBefore(any(LocalDateTime.class)))
                .thenReturn(List.of(guest));

        guestDemoService.cleanupExpiredGuestProfiles();

        InOrder order = inOrder(expenseRepository, incomeRepository, categoryRepository, profileRepository);
        order.verify(expenseRepository).deleteByProfileId(99L);
        order.verify(incomeRepository).deleteByProfileId(99L);
        order.verify(categoryRepository).deleteByProfileId(99L);
        order.verify(profileRepository).delete(guest);
    }

    @Test
    void cleanupShouldIgnoreWhenNoExpiredGuestsExist() {
        when(profileRepository.findByIsGuestTrueAndCreatedAtBefore(any(LocalDateTime.class)))
                .thenReturn(List.of());

        guestDemoService.cleanupExpiredGuestProfiles();

        verify(expenseRepository, never()).deleteByProfileId(any());
        verify(incomeRepository, never()).deleteByProfileId(any());
        verify(categoryRepository, never()).deleteByProfileId(any());
        verify(profileRepository, never()).delete(any(ProfileEntity.class));
    }
}
