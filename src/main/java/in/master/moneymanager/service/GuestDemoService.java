package in.master.moneymanager.service;

import in.master.moneymanager.entity.CategoryEntity;
import in.master.moneymanager.entity.ExpenseEntity;
import in.master.moneymanager.entity.IncomeEntity;
import in.master.moneymanager.entity.ProfileEntity;
import in.master.moneymanager.repository.CategoryRepository;
import in.master.moneymanager.repository.ExpenseRepository;
import in.master.moneymanager.repository.IncomeRepository;
import in.master.moneymanager.repository.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class GuestDemoService {

    private final ProfileRepository profileRepository;
    private final CategoryRepository categoryRepository;
    private final IncomeRepository incomeRepository;
    private final ExpenseRepository expenseRepository;

    @Value("${guest.cleanup-hours:24}")
    private long cleanupHours;

    @Transactional
    public void seedDemoData(ProfileEntity guestProfile) {
        CategoryEntity salary = categoryRepository.save(CategoryEntity.builder()
                .name("Salary").type("income").icon("wallet").profile(guestProfile).build());
        CategoryEntity freelance = categoryRepository.save(CategoryEntity.builder()
                .name("Freelance").type("income").icon("briefcase").profile(guestProfile).build());
        CategoryEntity food = categoryRepository.save(CategoryEntity.builder()
                .name("Food").type("expense").icon("utensils").profile(guestProfile).build());
        CategoryEntity rent = categoryRepository.save(CategoryEntity.builder()
                .name("Rent").type("expense").icon("house").profile(guestProfile).build());
        CategoryEntity travel = categoryRepository.save(CategoryEntity.builder()
                .name("Travel").type("expense").icon("car").profile(guestProfile).build());

        LocalDate today = LocalDate.now();
        incomeRepository.saveAll(List.of(
                IncomeEntity.builder().name("Monthly salary").icon("wallet")
                        .amount(new BigDecimal("75000.00")).date(today.minusDays(3))
                        .category(salary).profile(guestProfile).build(),
                IncomeEntity.builder().name("Project payment").icon("briefcase")
                        .amount(new BigDecimal("18000.00")).date(today.minusDays(10))
                        .category(freelance).profile(guestProfile).build()
        ));

        expenseRepository.saveAll(List.of(
                ExpenseEntity.builder().name("Apartment rent").icon("house")
                        .amount(new BigDecimal("22000.00")).date(today.minusDays(1))
                        .category(rent).profile(guestProfile).build(),
                ExpenseEntity.builder().name("Groceries").icon("utensils")
                        .amount(new BigDecimal("2450.50")).date(today.minusDays(2))
                        .category(food).profile(guestProfile).build(),
                ExpenseEntity.builder().name("Metro pass").icon("car")
                        .amount(new BigDecimal("900.00")).date(today.minusDays(4))
                        .category(travel).profile(guestProfile).build()
        ));
    }

    @Scheduled(cron = "${guest.cleanup-cron:0 0 * * * *}")
    @Transactional
    public void cleanupExpiredGuestProfiles() {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(cleanupHours);
        List<ProfileEntity> expiredGuests = profileRepository.findByIsGuestTrueAndCreatedAtBefore(cutoff);

        for (ProfileEntity guest : expiredGuests) {
            expenseRepository.deleteByProfileId(guest.getId());
            incomeRepository.deleteByProfileId(guest.getId());
            categoryRepository.deleteByProfileId(guest.getId());
            profileRepository.delete(guest);
        }
    }
}
