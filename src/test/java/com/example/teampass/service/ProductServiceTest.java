package com.example.teampass.service;

import com.example.teampass.dto.CreateProductRequest;
import com.example.teampass.dto.ProductFilter;
import com.example.teampass.dto.UpdateProductRequest;
import com.example.teampass.exception.AlreadyExistsException;
import com.example.teampass.exception.InactiveProductException;
import com.example.teampass.exception.ProductWithoutCategoryException;
import com.example.teampass.model.department.Department;
import com.example.teampass.model.license.License;
import com.example.teampass.model.license.LicenseStatus;
import com.example.teampass.model.product.Category;
import com.example.teampass.model.product.Currency;
import com.example.teampass.model.product.Price;
import com.example.teampass.model.product.Product;
import com.example.teampass.model.user.Email;
import com.example.teampass.model.user.User;
import com.example.teampass.repository.CategoryRepository;
import com.example.teampass.repository.DepartmentRepository;
import com.example.teampass.repository.LicenseRepository;
import com.example.teampass.repository.ProductRepository;
import com.example.teampass.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ProductServiceTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private LicenseRepository licenseRepository;

    private Category ideCategory;
    private Category cloudCategory;

    @BeforeEach
    void setUp() {
        ideCategory = categoryRepository.save(new Category("IDE"));
        cloudCategory = categoryRepository.save(new Category("Cloud"));
    }

    @Test
    void createProduct_validInput_savesActiveProductWithCategories() {
        CreateProductRequest request = new CreateProductRequest(
                "IntelliJ IDEA",
                "Java IDE",
                20,
                new Price(Currency.EUR, new BigDecimal("19.99")),
                new HashSet<>(Set.of(ideCategory))
        );

        Product created = productService.createProduct(request);

        assertNotNull(created.getId());
        assertEquals("IntelliJ IDEA", created.getName());
        assertEquals("Java IDE", created.getDescription());
        assertEquals(20, created.getMaxSeatsCount());
        assertEquals(Currency.EUR, created.getPrice().currency());
        assertEquals(0, new BigDecimal("19.99").compareTo(created.getPrice().amount()));
        assertEquals(1, created.getCategories().size());
        assertTrue(created.isActive());
        assertTrue(productRepository.existsById(created.getId()));
    }

    @Test
    void createProduct_duplicateName_throwsAlreadyExistsException() {
        productService.createProduct(new CreateProductRequest(
                "GitHub", null, 10,
                new Price(Currency.USD, new BigDecimal("21.00")),
                new HashSet<>(Set.of(cloudCategory))
        ));

        assertThrows(AlreadyExistsException.class, () ->
                productService.createProduct(new CreateProductRequest(
                        "GitHub", "Duplicate", 5,
                        new Price(Currency.USD, new BigDecimal("10.00")),
                        new HashSet<>(Set.of(cloudCategory))
                )));
    }

    @Test
    void createProduct_nullOrEmptyCategories_throwsProductWithoutCategoryException() {
        assertThrows(ProductWithoutCategoryException.class, () ->
                productService.createProduct(new CreateProductRequest(
                        "NoCatNull", null, 10,
                        new Price(Currency.CZK, new BigDecimal("500.00")),
                        null
                )));

        assertThrows(ProductWithoutCategoryException.class, () ->
                productService.createProduct(new CreateProductRequest(
                        "NoCatEmpty", null, 10,
                        new Price(Currency.CZK, new BigDecimal("500.00")),
                        Set.of()
                )));
    }

    @Test
    void getProductOrThrow_found_returnsProduct() {
        Product created = productService.createProduct(new CreateProductRequest(
                "Figma", null, 15,
                new Price(Currency.EUR, new BigDecimal("15.00")),
                new HashSet<>(Set.of(ideCategory))
        ));

        Product found = productService.getProductOrThrow(created.getId());

        assertEquals(created.getId(), found.getId());
        assertEquals("Figma", found.getName());
    }

    @Test
    void getProductOrThrow_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                productService.getProductOrThrow(999999L));
    }

    @Test
    void getActiveProductOrThrow_active_returnsProduct() {
        Product created = productService.createProduct(new CreateProductRequest(
                "AWS", null, null,
                new Price(Currency.USD, new BigDecimal("100.00")),
                new HashSet<>(Set.of(cloudCategory))
        ));

        Product found = productService.getActiveProductOrThrow(created.getId());

        assertEquals(created.getId(), found.getId());
        assertTrue(found.isActive());
    }

    @Test
    void getActiveProductOrThrow_inactive_throwsInactiveProductException() {
        Product created = productService.createProduct(new CreateProductRequest(
                "LegacyTool", null, 5,
                new Price(Currency.CZK, new BigDecimal("300.00")),
                new HashSet<>(Set.of(ideCategory))
        ));
        created.setActive(false);
        productRepository.save(created);

        assertThrows(InactiveProductException.class, () ->
                productService.getActiveProductOrThrow(created.getId()));
    }

    @Test
    void updateProduct_allFields_updatesProduct() {
        Product created = productService.createProduct(new CreateProductRequest(
                "Docker", "Old desc", 10,
                new Price(Currency.USD, new BigDecimal("10.00")),
                new HashSet<>(Set.of(cloudCategory))
        ));

        Product updated = productService.updateProduct(created.getId(), new UpdateProductRequest(
                "Docker Pro",
                "New desc",
                50,
                new Price(Currency.EUR, new BigDecimal("12.00")),
                new HashSet<>(Set.of(ideCategory, cloudCategory))
        ));

        assertEquals("Docker Pro", updated.getName());
        assertEquals("New desc", updated.getDescription());
        assertEquals(50, updated.getMaxSeatsCount());
        assertEquals(Currency.EUR, updated.getPrice().currency());
        assertEquals(0, new BigDecimal("12.00").compareTo(updated.getPrice().amount()));
        assertEquals(2, updated.getCategories().size());
        assertTrue(updated.isActive());
    }

    @Test
    void updateProduct_partialFields_updatesOnlyNonNullFields() {
        Product created = productService.createProduct(new CreateProductRequest(
                "Slack", "Chat", 100,
                new Price(Currency.USD, new BigDecimal("8.00")),
                new HashSet<>(Set.of(cloudCategory))
        ));

        Product updated = productService.updateProduct(created.getId(), new UpdateProductRequest(
                null, "Team chat", null, null, null
        ));

        assertEquals("Slack", updated.getName());
        assertEquals("Team chat", updated.getDescription());
        assertEquals(100, updated.getMaxSeatsCount());
        assertTrue(updated.isActive());
    }

    @Test
    void updateProduct_emptyRequest_returnsUnchangedProduct() {
        Product created = productService.createProduct(new CreateProductRequest(
                "Notion", "Docs", 30,
                new Price(Currency.USD, new BigDecimal("10.00")),
                new HashSet<>(Set.of(cloudCategory))
        ));

        Product updated = productService.updateProduct(created.getId(),
                new UpdateProductRequest(null, null, null, null, null));

        assertEquals("Notion", updated.getName());
        assertEquals("Docs", updated.getDescription());
    }

    @Test
    void updateProduct_sameName_updatesOtherFieldsWithoutError() {
        Product created = productService.createProduct(new CreateProductRequest(
                "Linear", "Tracker", 25,
                new Price(Currency.USD, new BigDecimal("8.00")),
                new HashSet<>(Set.of(cloudCategory))
        ));

        Product updated = productService.updateProduct(created.getId(), new UpdateProductRequest(
                "Linear", "Updated tracker", null, null, null
        ));

        assertEquals("Linear", updated.getName());
        assertEquals("Updated tracker", updated.getDescription());
    }

    @Test
    void updateProduct_duplicateName_throwsAlreadyExistsException() {
        productService.createProduct(new CreateProductRequest(
                "Jira", null, 10,
                new Price(Currency.USD, new BigDecimal("10.00")),
                new HashSet<>(Set.of(cloudCategory))
        ));
        Product second = productService.createProduct(new CreateProductRequest(
                "Trello", null, 10,
                new Price(Currency.USD, new BigDecimal("5.00")),
                new HashSet<>(Set.of(cloudCategory))
        ));

        assertThrows(AlreadyExistsException.class, () ->
                productService.updateProduct(second.getId(), new UpdateProductRequest(
                        "Jira", null, null, null, null
                )));
    }

    @Test
    void updateProduct_emptyCategories_throwsProductWithoutCategoryException() {
        Product created = productService.createProduct(new CreateProductRequest(
                "Datadog", null, 10,
                new Price(Currency.USD, new BigDecimal("15.00")),
                new HashSet<>(Set.of(cloudCategory))
        ));

        assertThrows(ProductWithoutCategoryException.class, () ->
                productService.updateProduct(created.getId(), new UpdateProductRequest(
                        null, null, null, null, Set.of()
                )));
    }

    @Test
    void updateProduct_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                productService.updateProduct(999999L, new UpdateProductRequest(
                        "Anything", null, null, null, null
                )));
    }

    @Test
    void findAllByFilter_nullOrEmptyFilter_returnsAllProducts() {
        productService.createProduct(new CreateProductRequest(
                "IntelliJ", null, 10,
                new Price(Currency.EUR, new BigDecimal("20.00")),
                new HashSet<>(Set.of(ideCategory))
        ));
        productService.createProduct(new CreateProductRequest(
                "AWS", null, null,
                new Price(Currency.USD, new BigDecimal("100.00")),
                new HashSet<>(Set.of(cloudCategory))
        ));

        assertEquals(2, productService.findAllByFilter(null).size());
        assertEquals(2, productService.findAllByFilter(
                new ProductFilter(null, null, null, null, null, null, null)).size());
    }

    @Test
    void findAllByFilter_byNameCurrencyAndPriceRange_returnsMatchingProducts() {
        productService.createProduct(new CreateProductRequest(
                "JetBrains Rider", null, 10,
                new Price(Currency.EUR, new BigDecimal("15.00")),
                new HashSet<>(Set.of(ideCategory))
        ));
        productService.createProduct(new CreateProductRequest(
                "JetBrains All", null, 10,
                new Price(Currency.EUR, new BigDecimal("30.00")),
                new HashSet<>(Set.of(ideCategory))
        ));
        productService.createProduct(new CreateProductRequest(
                "JetBrains USD", null, 10,
                new Price(Currency.USD, new BigDecimal("15.00")),
                new HashSet<>(Set.of(ideCategory))
        ));

        List<Product> result = productService.findAllByFilter(new ProductFilter(
                "jetbrains", Currency.EUR, new BigDecimal("10.00"), new BigDecimal("20.00"),
                null, null, null
        ));

        assertEquals(1, result.size());
        assertEquals("JetBrains Rider", result.getFirst().getName());
    }

    @Test
    void findAllByFilter_byCategoryId_returnsDistinctProductsInCategory() {
        productService.createProduct(new CreateProductRequest(
                "GitHub Codespaces", null, 10,
                new Price(Currency.USD, new BigDecimal("20.00")),
                new HashSet<>(Set.of(ideCategory, cloudCategory))
        ));
        productService.createProduct(new CreateProductRequest(
                "AWS", null, null,
                new Price(Currency.USD, new BigDecimal("50.00")),
                new HashSet<>(Set.of(cloudCategory))
        ));

        List<Product> ideProducts = productService.findAllByFilter(
                new ProductFilter(null, null, null, null, null, ideCategory.getId(), null));

        assertEquals(1, ideProducts.size());
        assertEquals("GitHub Codespaces", ideProducts.getFirst().getName());
    }

    @Test
    void findAllByFilter_byActiveStatus_filtersCorrectly() {
        productService.createProduct(new CreateProductRequest(
                "ActiveTool", null, 10,
                new Price(Currency.CZK, new BigDecimal("100.00")),
                new HashSet<>(Set.of(ideCategory))
        ));
        Product inactive = productService.createProduct(new CreateProductRequest(
                "InactiveTool", null, 10,
                new Price(Currency.CZK, new BigDecimal("100.00")),
                new HashSet<>(Set.of(ideCategory))
        ));
        inactive.setActive(false);
        productRepository.save(inactive);

        List<Product> activeOnly = productService.findAllByFilter(
                new ProductFilter(null, null, null, null, true, null, null));
        List<Product> inactiveOnly = productService.findAllByFilter(
                new ProductFilter(null, null, null, null, false, null, null));

        assertEquals(1, activeOnly.size());
        assertEquals("ActiveTool", activeOnly.getFirst().getName());
        assertEquals(1, inactiveOnly.size());
        assertEquals("InactiveTool", inactiveOnly.getFirst().getName());
    }

    @Test
    void findAllByFilter_onlyWithAvailableSeats_excludesFullAndIncludesUnlimitedAndAvailable() {
        Department dept = new Department();
        dept.setName("FilterDept");
        dept.setDefaultMonthlyLimit(new BigDecimal("10000.00"));
        dept = departmentRepository.save(dept);

        User user = userRepository.save(User.builder()
                .email(new Email("filter.user@teampass.test"))
                .passwordHash("hashed")
                .name("Test")
                .surname("User")
                .personId("FLT-1")
                .department(dept)
                .build());

        Product fullProduct = productService.createProduct(new CreateProductRequest(
                "FullTool", null, 1,
                new Price(Currency.EUR, new BigDecimal("10.00")),
                new HashSet<>(Set.of(ideCategory))
        ));
        Product releasedOnlyProduct = productService.createProduct(new CreateProductRequest(
                "ReleasedSeatTool", null, 1,
                new Price(Currency.EUR, new BigDecimal("10.00")),
                new HashSet<>(Set.of(ideCategory))
        ));
        Product unlimitedProduct = productService.createProduct(new CreateProductRequest(
                "UnlimitedTool", null, null,
                new Price(Currency.EUR, new BigDecimal("10.00")),
                new HashSet<>(Set.of(ideCategory))
        ));

        licenseRepository.save(License.builder()
                .user(user)
                .product(fullProduct)
                .lockedPrice(new BigDecimal("250.00"))
                .status(LicenseStatus.ACTIVE)
                .build());
        licenseRepository.save(License.builder()
                .user(user)
                .product(releasedOnlyProduct)
                .lockedPrice(new BigDecimal("250.00"))
                .status(LicenseStatus.RELEASED)
                .build());

        List<Product> available = productService.findAllByFilter(
                new ProductFilter(null, null, null, null, null, null, true));

        assertEquals(2, available.size());
        Set<String> names = Set.of(available.get(0).getName(), available.get(1).getName());
        assertTrue(names.contains("ReleasedSeatTool"));
        assertTrue(names.contains("UnlimitedTool"));
        assertFalse(names.contains("FullTool"));
    }

    @Test
    void findAllByFilter_invalidPriceRange_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                productService.findAllByFilter(new ProductFilter(
                        null, null, new BigDecimal("500.00"), new BigDecimal("100.00"), null, null, null
                )));
    }
}
