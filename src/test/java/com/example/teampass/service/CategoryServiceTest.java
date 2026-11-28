package com.example.teampass.service;

import com.example.teampass.exception.AlreadyExistsException;
import com.example.teampass.model.product.Category;
import com.example.teampass.repository.CategoryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class CategoryServiceTest {

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Test
    void createCategory_validInput_savesCategory() {
        Category created = categoryService.createCategory("IDE");

        assertNotNull(created.getId());
        assertEquals("IDE", created.getName());
        assertTrue(categoryRepository.existsById(created.getId()));
    }

    @Test
    void createCategory_duplicateName_throwsAlreadyExistsException() {
        categoryService.createCategory("IDE");

        assertThrows(AlreadyExistsException.class, () ->
                categoryService.createCategory("IDE"));
    }

    @Test
    void getCategoryOrThrow_byId_found_returnsCategory() {
        Category created = categoryService.createCategory("Design");

        Category found = categoryService.getCategoryOrThrow(created.getId());

        assertEquals(created.getId(), found.getId());
        assertEquals("Design", found.getName());
    }

    @Test
    void getCategoryOrThrow_byId_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                categoryService.getCategoryOrThrow(999999L));
    }

    @Test
    void getCategoryOrThrow_byName_found_returnsCategory() {
        Category created = categoryService.createCategory("Cloud");

        Category found = categoryService.getCategoryOrThrow("Cloud");

        assertEquals(created.getId(), found.getId());
    }

    @Test
    void getCategoryOrThrow_byName_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                categoryService.getCategoryOrThrow("Unknown"));
    }

    @Test
    void updateCategory_newUniqueName_updatesCategory() {
        Category created = categoryService.createCategory("VCS");

        Category updated = categoryService.updateCategory(created.getId(), "Version Control");

        assertEquals("Version Control", updated.getName());
    }

    @Test
    void updateCategory_sameName_returnsUnchangedCategory() {
        Category created = categoryService.createCategory("Monitoring");

        Category updated = categoryService.updateCategory(created.getId(), "Monitoring");

        assertEquals(created.getId(), updated.getId());
        assertEquals("Monitoring", updated.getName());
    }

    @Test
    void updateCategory_duplicateName_throwsAlreadyExistsException() {
        categoryService.createCategory("Security");
        Category second = categoryService.createCategory("CI/CD");

        assertThrows(AlreadyExistsException.class, () ->
                categoryService.updateCategory(second.getId(), "Security"));
    }

    @Test
    void updateCategory_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                categoryService.updateCategory(999999L, "NewName"));
    }

    @Test
    void deleteCategory_existing_deletesCategory() {
        Category created = categoryService.createCategory("TempCategory");

        boolean deleted = categoryService.deleteCategory(created.getId());

        assertTrue(deleted);
        assertFalse(categoryRepository.existsById(created.getId()));
    }

    @Test
    void deleteCategory_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                categoryService.deleteCategory(999999L));
    }
}
