package in.master.moneymanager.service;

import in.master.moneymanager.dto.CategoryDTO;
import in.master.moneymanager.entity.CategoryEntity;
import in.master.moneymanager.entity.ProfileEntity;
import in.master.moneymanager.exception.DuplicateResourceException;
import in.master.moneymanager.exception.ResourceNotFoundException;
import in.master.moneymanager.repository.CategoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock private ProfileService profileService;
    @Mock private CategoryRepository categoryRepository;
    @InjectMocks private CategoryService categoryService;

    private ProfileEntity profile;

    @BeforeEach
    void setUp() {
        profile = ProfileEntity.builder().id(1L).email("user@test.com").fullName("Test User").build();
        when(profileService.getCurrentProfile()).thenReturn(profile);
    }

    @Test
    void saveCategoryShouldReturnSavedCategory() {
        CategoryDTO dto = CategoryDTO.builder().name("Food").icon("utensils").type("expense").build();
        CategoryEntity saved = CategoryEntity.builder().id(10L).name("Food").icon("utensils")
                .type("expense").profile(profile).build();
        when(categoryRepository.existsByNameAndProfileId("Food", 1L)).thenReturn(false);
        when(categoryRepository.save(any(CategoryEntity.class))).thenReturn(saved);

        CategoryDTO result = categoryService.saveCategory(dto);

        assertEquals(10L, result.getId());
        assertEquals("Food", result.getName());
        verify(categoryRepository).save(any(CategoryEntity.class));
    }

    @Test
    void saveCategoryShouldRejectDuplicateName() {
        CategoryDTO dto = CategoryDTO.builder().name("Food").type("expense").build();
        when(categoryRepository.existsByNameAndProfileId("Food", 1L)).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> categoryService.saveCategory(dto));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void getCategoriesForCurrentUserShouldReturnOwnedCategories() {
        CategoryEntity category = CategoryEntity.builder().id(10L).name("Food").profile(profile).build();
        when(categoryRepository.findByProfileId(1L)).thenReturn(List.of(category));

        List<CategoryDTO> result = categoryService.getCategoriesForCurrentUser();

        assertEquals(1, result.size());
        assertEquals("Food", result.get(0).getName());
    }

    @Test
    void getCategoriesByTypeShouldFilterOwnedCategories() {
        CategoryEntity category = CategoryEntity.builder().id(10L).name("Salary").type("income").profile(profile).build();
        when(categoryRepository.findByTypeAndProfileId("income", 1L)).thenReturn(List.of(category));

        List<CategoryDTO> result = categoryService.getCategoriesByTypeForCurrentUser("income");

        assertEquals(1, result.size());
        assertEquals("Salary", result.get(0).getName());
    }

    @Test
    void updateCategoryShouldUpdateOwnedCategory() {
        CategoryEntity existing = CategoryEntity.builder().id(10L).name("Old").icon("old").profile(profile).build();
        when(categoryRepository.findByIdAndProfileId(10L, 1L)).thenReturn(Optional.of(existing));
        when(categoryRepository.save(existing)).thenReturn(existing);

        CategoryDTO result = categoryService.updateCategory(10L,
                CategoryDTO.builder().name("New").icon("new").build());

        assertEquals("New", result.getName());
        assertEquals("new", result.getIcon());
    }

    @Test
    void updateCategoryShouldRejectMissingOrUnauthorizedCategory() {
        when(categoryRepository.findByIdAndProfileId(99L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> categoryService.updateCategory(99L, CategoryDTO.builder().name("New").build()));
        verify(categoryRepository, never()).save(any());
    }
}
