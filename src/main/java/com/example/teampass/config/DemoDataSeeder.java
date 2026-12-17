package com.example.teampass.config;

import com.example.teampass.model.department.Department;
import com.example.teampass.model.product.Category;
import com.example.teampass.model.product.Currency;
import com.example.teampass.model.product.Price;
import com.example.teampass.model.product.Product;
import com.example.teampass.model.user.Email;
import com.example.teampass.model.user.Role;
import com.example.teampass.model.user.User;
import com.example.teampass.repository.CategoryRepository;
import com.example.teampass.repository.DepartmentRepository;
import com.example.teampass.repository.ProductRepository;
import com.example.teampass.repository.UserRepository;
import com.example.teampass.service.LicenseRequestService;
import com.example.teampass.service.LicenseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Seeds initial demo data when running with the {@code dev} or {@code demo} Spring profile.
 */
@Slf4j
@Component
@Profile({"dev", "demo"})
@RequiredArgsConstructor
public class DemoDataSeeder implements CommandLineRunner {

    private static final String DEMO_PASSWORD = "password123";

    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final LicenseService licenseService;
    private final LicenseRequestService licenseRequestService;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        if (departmentRepository.count() > 0 || userRepository.count() > 0) {
            return;
        }

        Department engineering = createDepartment("Engineering", new BigDecimal("50000.00"));
        Department design = createDepartment("Design", new BigDecimal("20000.00"));

        User admin = createUser("admin@teampass.dev", "Admin", "FinOps", "ADM-001", engineering, Role.ADMIN);
        User manager = createUser("manager@teampass.dev", "Petr", "Svoboda", "MGR-001", engineering, Role.DEPARTMENT_MANAGER);
        User employee = createUser("employee@teampass.dev", "Jan", "Novak", "EMP-001", engineering, Role.EMPLOYEE);
        createUser("designer@teampass.dev", "Eva", "Kralova", "EMP-002", design, Role.EMPLOYEE);

        Category ide = categoryRepository.save(new Category("IDE"));
        Category designCategory = categoryRepository.save(new Category("Design"));
        Category cloud = categoryRepository.save(new Category("Cloud"));

        Product jetbrains = createProduct("JetBrains All Products", "IDE suite for developers", 10,
                new Price(Currency.EUR, new BigDecimal("25.00")), Set.of(ide));
        Product figma = createProduct("Figma", "Collaborative UI/UX design tool", 5,
                new Price(Currency.EUR, new BigDecimal("15.00")), Set.of(designCategory));
        createProduct("AWS Sandbox", "Cloud sandbox environment", null,
                new Price(Currency.USD, new BigDecimal("50.00")), Set.of(cloud));

        licenseService.acquireLicenseForSelf(manager.getId(), jetbrains.getId());
        licenseRequestService.requestLicense(employee.getId(), figma.getId(), "Need Figma access for product specs");

        log.info("Seeded demo data: admin={}, manager={}, employee={}",
                admin.getEmail().value(), manager.getEmail().value(), employee.getEmail().value());
    }

    private Department createDepartment(String name, BigDecimal defaultMonthlyLimit) {
        Department department = new Department();
        department.setName(name);
        department.setDefaultMonthlyLimit(defaultMonthlyLimit);
        return departmentRepository.save(department);
    }

    private User createUser(
            String email,
            String name,
            String surname,
            String personId,
            Department department,
            Role role
    ) {
        User user = User.builder()
                .email(new Email(email))
                .passwordHash(passwordEncoder.encode(DEMO_PASSWORD))
                .name(name)
                .surname(surname)
                .personId(personId)
                .department(department)
                .role(role)
                .build();
        return userRepository.save(user);
    }

    private Product createProduct(
            String name,
            String description,
            Integer maxSeatsCount,
            Price price,
            Set<Category> categories
    ) {
        Product product = Product.builder()
                .name(name)
                .description(description)
                .maxSeatsCount(maxSeatsCount)
                .price(price)
                .categories(categories)
                .build();
        return productRepository.save(product);
    }
}
