package com.example.teampass.service;

import com.example.teampass.exception.InactiveProductException;
import com.example.teampass.model.department.Department;
import com.example.teampass.model.department.DepartmentMonthlyBudget;
import com.example.teampass.model.license.License;
import com.example.teampass.model.license.LicenseRequest;
import com.example.teampass.model.license.LicenseRequestStatus;
import com.example.teampass.model.license.LicenseStatus;
import com.example.teampass.model.product.Currency;
import com.example.teampass.model.product.Price;
import com.example.teampass.model.product.Product;
import com.example.teampass.model.user.Email;
import com.example.teampass.model.user.Role;
import com.example.teampass.model.user.User;
import com.example.teampass.repository.DepartmentMonthlyBudgetRepository;
import com.example.teampass.repository.DepartmentRepository;
import com.example.teampass.repository.LicenseRepository;
import com.example.teampass.repository.LicenseRequestRepository;
import com.example.teampass.repository.ProductRepository;
import com.example.teampass.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ProductLifecycleServiceTest {

    @Autowired
    private ProductLifecycleService productLifecycleService;
    @Autowired
    private LicenseService licenseService;
    @Autowired
    private LicenseRequestService licenseRequestService;

    @Autowired
    private DepartmentRepository departmentRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private LicenseRepository licenseRepository;
    @Autowired
    private LicenseRequestRepository licenseRequestRepository;
    @Autowired
    private DepartmentMonthlyBudgetRepository budgetRepository;

    private Department engineering;
    private Department design;
    private User engUser1;
    private User engUser2;
    private User engManager;
    private User designUser;
    private User pendingUser;
    private User releasedUser;
    private Product product;

    @BeforeEach
    void setUp() {
        engineering = new Department();
        engineering.setName("Engineering");
        engineering.setDefaultMonthlyLimit(new BigDecimal("10000.00"));
        engineering = departmentRepository.save(engineering);

        design = new Department();
        design.setName("Design");
        design.setDefaultMonthlyLimit(new BigDecimal("10000.00"));
        design = departmentRepository.save(design);

        engUser1 = saveUser("eng1@teampass.test", "ENG-1", engineering, Role.EMPLOYEE);
        engUser2 = saveUser("eng2@teampass.test", "ENG-2", engineering, Role.EMPLOYEE);
        engManager = saveUser("eng.mgr@teampass.test", "ENG-MGR", engineering, Role.DEPARTMENT_MANAGER);
        designUser = saveUser("design1@teampass.test", "DES-1", design, Role.EMPLOYEE);
        pendingUser = saveUser("pending@teampass.test", "ENG-3", engineering, Role.EMPLOYEE);
        releasedUser = saveUser("released@teampass.test", "ENG-4", engineering, Role.EMPLOYEE);

        product = new Product();
        product.setName("JetBrains All Products");
        product.setMaxSeatsCount(10);
        product.setPrice(new Price(Currency.EUR, new BigDecimal("25.00")));
        product.setActive(true);
        product = productRepository.save(product);
    }

    private User saveUser(String email, String personId, Department department, Role role) {
        User user = User.builder()
                .email(new Email(email))
                .passwordHash("hashed-password")
                .name("Test")
                .surname("User")
                .personId(personId)
                .department(department)
                .role(role)
                .build();
        return userRepository.save(user);
    }

    @Test
    void deactivateProduct_withActiveLicensesAcrossDepartmentsAndPendingRequests_deactivatesRevokesRefundsAndCancels() {
        License engLicense1 = licenseService.issueLicense(engUser1, product);
        License engLicense2 = licenseService.issueLicense(engUser2, product);
        License designLicense = licenseService.issueLicense(designUser, product);

        License releasedLicense = licenseService.issueLicense(releasedUser, product);
        licenseService.releaseLicense(releasedLicense.getId(), releasedUser.getId());

        LicenseRequest pendingRequest = licenseRequestService.requestLicense(
                pendingUser.getId(), product.getId(), "Need IDE");
        LicenseRequest deniedRequest = licenseRequestService.requestLicense(
                engManager.getId(), product.getId(), "Will be denied");
        licenseRequestService.rejectRequest(deniedRequest.getId(), engManager.getId());

        productLifecycleService.deactivateProduct(product.getId());

        Product updatedProduct = productRepository.findById(product.getId()).orElseThrow();
        assertFalse(updatedProduct.isActive());

        License updatedEng1 = licenseRepository.findById(engLicense1.getId()).orElseThrow();
        License updatedEng2 = licenseRepository.findById(engLicense2.getId()).orElseThrow();
        License updatedDesign = licenseRepository.findById(designLicense.getId()).orElseThrow();
        License updatedReleased = licenseRepository.findById(releasedLicense.getId()).orElseThrow();

        assertEquals(LicenseStatus.REVOKED, updatedEng1.getStatus());
        assertNotNull(updatedEng1.getReleasedAt());
        assertEquals(LicenseStatus.REVOKED, updatedEng2.getStatus());
        assertNotNull(updatedEng2.getReleasedAt());
        assertEquals(LicenseStatus.REVOKED, updatedDesign.getStatus());
        assertNotNull(updatedDesign.getReleasedAt());
        assertEquals(LicenseStatus.RELEASED, updatedReleased.getStatus());

        LicenseRequest updatedPending = licenseRequestRepository.findById(pendingRequest.getId()).orElseThrow();
        LicenseRequest updatedDenied = licenseRequestRepository.findById(deniedRequest.getId()).orElseThrow();
        assertEquals(LicenseRequestStatus.CANCELLED, updatedPending.getStatus());
        assertEquals(LicenseRequestStatus.DENIED, updatedDenied.getStatus());

        LocalDateTime now = LocalDateTime.now();
        DepartmentMonthlyBudget engBudget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(engineering.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();
        DepartmentMonthlyBudget designBudget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(design.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(engBudget.getSpent()));
        assertEquals(0, BigDecimal.ZERO.compareTo(designBudget.getSpent()));
    }

    @Test
    void deactivateProduct_noLicensesOrRequests_deactivatesProductCleanly() {
        productLifecycleService.deactivateProduct(product.getId());

        Product updated = productRepository.findById(product.getId()).orElseThrow();
        assertFalse(updated.isActive());
    }

    @Test
    void deactivateProduct_alreadyInactive_throwsInactiveProductException() {
        productLifecycleService.deactivateProduct(product.getId());

        assertThrows(InactiveProductException.class, () ->
                productLifecycleService.deactivateProduct(product.getId()));
    }

    @Test
    void deactivateProduct_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                productLifecycleService.deactivateProduct(999999L));
    }

    @Test
    void activateProduct_inactiveProduct_setsActiveTrue() {
        productLifecycleService.deactivateProduct(product.getId());
        assertFalse(productRepository.findById(product.getId()).orElseThrow().isActive());

        productLifecycleService.activateProduct(product.getId());

        Product reactivated = productRepository.findById(product.getId()).orElseThrow();
        assertTrue(reactivated.isActive());
    }

    @Test
    void activateProduct_alreadyActive_remainsActive() {
        productLifecycleService.activateProduct(product.getId());

        Product updated = productRepository.findById(product.getId()).orElseThrow();
        assertTrue(updated.isActive());
    }

    @Test
    void activateProduct_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                productLifecycleService.activateProduct(999999L));
    }
}
