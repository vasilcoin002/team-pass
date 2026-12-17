package com.example.teampass.service;

import com.example.teampass.dto.LicenseFilter;
import com.example.teampass.exception.AccessDeniedException;
import com.example.teampass.exception.DuplicateLicenseRequestException;
import com.example.teampass.exception.InactiveProductException;
import com.example.teampass.exception.InactiveUserException;
import com.example.teampass.exception.InsufficientBudgetException;
import com.example.teampass.exception.InvalidLicenseStateException;
import com.example.teampass.exception.NoAvailableSeatsException;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class LicenseServiceTest {

    @Autowired
    private LicenseService licenseService;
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

    private Department department;
    private User employee;
    private User manager;
    private Product product;

    @BeforeEach
    void setUp() {
        department = new Department();
        department.setName("Platform");
        department.setDefaultMonthlyLimit(new BigDecimal("10000.00"));
        department = departmentRepository.save(department);

        employee = User.builder()
                .email(new Email("emp.self@teampass.test"))
                .passwordHash("hashed-password")
                .name("Jan")
                .surname("Novak")
                .personId("EMP-SELF-001")
                .department(department)
                .build();
        employee = userRepository.save(employee);

        manager = User.builder()
                .email(new Email("mgr.self@teampass.test"))
                .passwordHash("hashed-password")
                .name("Petr")
                .surname("Svoboda")
                .personId("MGR-SELF-001")
                .department(department)
                .build();
        manager.setRole(Role.DEPARTMENT_MANAGER);
        manager = userRepository.save(manager);

        product = new Product();
        product.setName("GitHub Enterprise");
        product.setMaxSeatsCount(5);
        product.setPrice(new Price(Currency.EUR, new BigDecimal("25.00")));
        product.setActive(true);
        product = productRepository.save(product);
    }

    @Test
    void acquireLicenseForSelf_validManager_issuesActiveLicenseAndUpdatesBudget() {
        License license = licenseService.acquireLicenseForSelf(manager.getId(), product.getId());

        assertNotNull(license.getId());
        assertEquals(LicenseStatus.ACTIVE, license.getStatus());
        assertEquals(manager.getId(), license.getUser().getId());
        assertEquals(product.getId(), license.getProduct().getId());
        assertEquals(0, new BigDecimal("625.00").compareTo(license.getLockedPrice()));

        LocalDateTime now = LocalDateTime.now();
        DepartmentMonthlyBudget budget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(department.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();
        assertEquals(0, new BigDecimal("625.00").compareTo(budget.getSpent()));
    }

    @Test
    void acquireLicenseForSelf_withExistingPendingRequest_cancelsPendingRequestAndIssuesLicense() {
        LicenseRequest pendingRequest = LicenseRequest.builder()
                .user(manager)
                .product(product)
                .message("Requested before promotion")
                .build();
        pendingRequest = licenseRequestRepository.save(pendingRequest);

        License license = licenseService.acquireLicenseForSelf(manager.getId(), product.getId());

        assertEquals(LicenseStatus.ACTIVE, license.getStatus());
        LicenseRequest updatedRequest = licenseRequestRepository.findById(pendingRequest.getId()).orElseThrow();
        assertEquals(LicenseRequestStatus.CANCELLED, updatedRequest.getStatus());
    }

    @Test
    void acquireLicenseForSelf_nonManager_throwsAccessDeniedException() {
        assertThrows(AccessDeniedException.class, () ->
                licenseService.acquireLicenseForSelf(employee.getId(), product.getId()));
    }

    @Test
    void acquireLicenseForSelf_inactiveManager_throwsInactiveUserException() {
        manager.setActive(false);
        userRepository.save(manager);

        assertThrows(InactiveUserException.class, () ->
                licenseService.acquireLicenseForSelf(manager.getId(), product.getId()));
    }

    @Test
    void acquireLicenseForSelf_inactiveProduct_throwsInactiveProductException() {
        product.setActive(false);
        productRepository.save(product);

        assertThrows(InactiveProductException.class, () ->
                licenseService.acquireLicenseForSelf(manager.getId(), product.getId()));
    }

    @Test
    void acquireLicenseForSelf_alreadyHasActiveLicense_throwsDuplicateLicenseRequestException() {
        licenseService.acquireLicenseForSelf(manager.getId(), product.getId());

        assertThrows(DuplicateLicenseRequestException.class, () ->
                licenseService.acquireLicenseForSelf(manager.getId(), product.getId()));
    }

    @Test
    void acquireLicenseForSelf_noAvailableSeats_throwsNoAvailableSeatsException() {
        product.setMaxSeatsCount(1);
        productRepository.save(product);

        License existing = License.builder()
                .user(employee)
                .product(product)
                .lockedPrice(new BigDecimal("625.00"))
                .status(LicenseStatus.ACTIVE)
                .build();
        licenseRepository.save(existing);

        assertThrows(NoAvailableSeatsException.class, () ->
                licenseService.acquireLicenseForSelf(manager.getId(), product.getId()));
    }

    @Test
    void acquireLicenseForSelf_insufficientBudget_throwsInsufficientBudgetException() {
        department.setDefaultMonthlyLimit(new BigDecimal("100.00"));
        departmentRepository.save(department);

        assertThrows(InsufficientBudgetException.class, () ->
                licenseService.acquireLicenseForSelf(manager.getId(), product.getId()));
    }

    @Test
    void releaseLicense_activeOwnLicense_setsReleasedAndRefundsBudget() {
        License license = licenseService.acquireLicenseForSelf(manager.getId(), product.getId());

        License released = licenseService.releaseLicense(license.getId(), manager.getId());

        assertEquals(LicenseStatus.RELEASED, released.getStatus());
        assertNotNull(released.getReleasedAt());

        LocalDateTime now = LocalDateTime.now();
        DepartmentMonthlyBudget budget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(department.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(budget.getSpent()));
    }

    @Test
    void releaseLicense_freesSeatForAnotherUser() {
        product.setMaxSeatsCount(1);
        productRepository.save(product);

        License first = licenseService.issueLicense(employee, product);
        licenseService.releaseLicense(first.getId(), employee.getId());

        License second = licenseService.acquireLicenseForSelf(manager.getId(), product.getId());
        assertEquals(LicenseStatus.ACTIVE, second.getStatus());
    }

    @Test
    void releaseLicense_differentUser_throwsAccessDeniedException() {
        License license = licenseService.issueLicense(employee, product);

        assertThrows(AccessDeniedException.class, () ->
                licenseService.releaseLicense(license.getId(), manager.getId()));
    }

    @Test
    void releaseLicense_inactiveUser_throwsInactiveUserException() {
        License license = licenseService.issueLicense(employee, product);
        employee.setActive(false);
        userRepository.save(employee);

        assertThrows(InactiveUserException.class, () ->
                licenseService.releaseLicense(license.getId(), employee.getId()));
    }

    @Test
    void releaseLicense_alreadyReleased_throwsInvalidLicenseStateException() {
        License license = licenseService.issueLicense(employee, product);
        licenseService.releaseLicense(license.getId(), employee.getId());

        assertThrows(InvalidLicenseStateException.class, () ->
                licenseService.releaseLicense(license.getId(), employee.getId()));
    }

    @Test
    void releaseLicense_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                licenseService.releaseLicense(999999L, employee.getId()));
    }

    @Test
    void revokeLicense_sameDepartmentManager_setsRevokedAndRefundsBudget() {
        License license = licenseService.issueLicense(employee, product);

        License revoked = licenseService.revokeLicense(license.getId(), manager.getId());

        assertEquals(LicenseStatus.REVOKED, revoked.getStatus());
        assertNotNull(revoked.getReleasedAt());

        LocalDateTime now = LocalDateTime.now();
        DepartmentMonthlyBudget budget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(department.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(budget.getSpent()));
    }

    @Test
    void revokeLicense_freesSeatForAnotherUser() {
        product.setMaxSeatsCount(1);
        productRepository.save(product);

        License first = licenseService.issueLicense(employee, product);
        licenseService.revokeLicense(first.getId(), manager.getId());

        License second = licenseService.acquireLicenseForSelf(manager.getId(), product.getId());
        assertEquals(LicenseStatus.ACTIVE, second.getStatus());
    }

    @Test
    void revokeLicense_differentDepartmentManager_throwsAccessDeniedException() {
        License license = licenseService.issueLicense(employee, product);

        Department otherDept = new Department();
        otherDept.setName("Sales");
        otherDept.setDefaultMonthlyLimit(new BigDecimal("5000.00"));
        otherDept = departmentRepository.save(otherDept);

        User otherManager = User.builder()
                .email(new Email("sales.mgr@teampass.test"))
                .passwordHash("hashed-password")
                .name("Lucie")
                .surname("Nova")
                .personId("MGR-SALES-001")
                .department(otherDept)
                .build();
        otherManager.setRole(Role.DEPARTMENT_MANAGER);
        otherManager = userRepository.save(otherManager);

        Long otherManagerId = otherManager.getId();
        assertThrows(AccessDeniedException.class, () ->
                licenseService.revokeLicense(license.getId(), otherManagerId));
    }

    @Test
    void revokeLicense_nonManager_throwsAccessDeniedException() {
        License license = licenseService.issueLicense(employee, product);

        assertThrows(AccessDeniedException.class, () ->
                licenseService.revokeLicense(license.getId(), employee.getId()));
    }

    @Test
    void revokeLicense_inactiveManager_throwsInactiveUserException() {
        License license = licenseService.issueLicense(employee, product);
        manager.setActive(false);
        userRepository.save(manager);

        assertThrows(InactiveUserException.class, () ->
                licenseService.revokeLicense(license.getId(), manager.getId()));
    }

    @Test
    void revokeLicense_alreadyRevoked_throwsInvalidLicenseStateException() {
        License license = licenseService.issueLicense(employee, product);
        licenseService.revokeLicense(license.getId(), manager.getId());

        assertThrows(InvalidLicenseStateException.class, () ->
                licenseService.revokeLicense(license.getId(), manager.getId()));
    }

    @Test
    void revokeLicense_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                licenseService.revokeLicense(999999L, manager.getId()));
    }

    @Test
    void issueLicense_newMonthWithExistingActiveLicense_initializesBudgetSpentFromActiveLicenses() {
        Product secondProduct = new Product();
        secondProduct.setName("Figma");
        secondProduct.setMaxSeatsCount(5);
        secondProduct.setPrice(new Price(Currency.EUR, new BigDecimal("10.00")));
        secondProduct.setActive(true);
        secondProduct = productRepository.save(secondProduct);

        licenseRepository.save(License.builder()
                .user(employee)
                .product(product)
                .lockedPrice(new BigDecimal("625.00"))
                .status(LicenseStatus.ACTIVE)
                .build());
        licenseRepository.save(License.builder()
                .user(employee)
                .product(secondProduct)
                .lockedPrice(new BigDecimal("250.00"))
                .status(LicenseStatus.RELEASED)
                .build());

        licenseService.acquireLicenseForSelf(manager.getId(), product.getId());

        LocalDateTime now = LocalDateTime.now();
        DepartmentMonthlyBudget budget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(department.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();
        assertEquals(0, new BigDecimal("1250.00").compareTo(budget.getSpent()));
    }

    @Test
    void releaseLicense_newMonthWithExistingActiveLicense_initializesBudgetAndRefundsToZero() {
        License existing = licenseRepository.save(License.builder()
                .user(employee)
                .product(product)
                .lockedPrice(new BigDecimal("625.00"))
                .status(LicenseStatus.ACTIVE)
                .build());

        License released = licenseService.releaseLicense(existing.getId(), employee.getId());

        assertEquals(LicenseStatus.RELEASED, released.getStatus());
        LocalDateTime now = LocalDateTime.now();
        DepartmentMonthlyBudget budget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(department.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(budget.getSpent()));
    }

    @Test
    void revokeLicense_newMonthWithExistingActiveLicense_initializesBudgetAndRefundsToZero() {
        License existing = licenseRepository.save(License.builder()
                .user(employee)
                .product(product)
                .lockedPrice(new BigDecimal("625.00"))
                .status(LicenseStatus.ACTIVE)
                .build());

        License revoked = licenseService.revokeLicense(existing.getId(), manager.getId());

        assertEquals(LicenseStatus.REVOKED, revoked.getStatus());
        LocalDateTime now = LocalDateTime.now();
        DepartmentMonthlyBudget budget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(department.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(budget.getSpent()));
    }

    @Test
    void revokeAllActiveLicensesForProduct_newMonthWithExistingActiveLicensesAcrossDepartments_initializesBudgetsAndRefunds() {
        Department secondDept = new Department();
        secondDept.setName("Design");
        secondDept.setDefaultMonthlyLimit(new BigDecimal("10000.00"));
        secondDept = departmentRepository.save(secondDept);

        User secondDeptUser = User.builder()
                .email(new Email("design.user@teampass.test"))
                .passwordHash("hashed-password")
                .name("Anna")
                .surname("Kralova")
                .personId("DES-NEW-001")
                .department(secondDept)
                .build();
        secondDeptUser = userRepository.save(secondDeptUser);

        Product otherProduct = new Product();
        otherProduct.setName("Figma");
        otherProduct.setMaxSeatsCount(5);
        otherProduct.setPrice(new Price(Currency.EUR, new BigDecimal("10.00")));
        otherProduct.setActive(true);
        otherProduct = productRepository.save(otherProduct);

        licenseRepository.save(License.builder()
                .user(employee)
                .product(product)
                .lockedPrice(new BigDecimal("625.00"))
                .status(LicenseStatus.ACTIVE)
                .build());
        licenseRepository.save(License.builder()
                .user(manager)
                .product(product)
                .lockedPrice(new BigDecimal("625.00"))
                .status(LicenseStatus.ACTIVE)
                .build());
        licenseRepository.save(License.builder()
                .user(secondDeptUser)
                .product(product)
                .lockedPrice(new BigDecimal("625.00"))
                .status(LicenseStatus.ACTIVE)
                .build());
        licenseRepository.save(License.builder()
                .user(secondDeptUser)
                .product(otherProduct)
                .lockedPrice(new BigDecimal("250.00"))
                .status(LicenseStatus.ACTIVE)
                .build());

        licenseService.revokeAllActiveLicensesForProduct(product.getId());

        LocalDateTime now = LocalDateTime.now();
        DepartmentMonthlyBudget firstBudget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(department.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();
        DepartmentMonthlyBudget secondBudget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(secondDept.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();

        assertEquals(0, BigDecimal.ZERO.compareTo(firstBudget.getSpent()));
        assertEquals(0, new BigDecimal("250.00").compareTo(secondBudget.getSpent()));
    }

    @Test
    void revalueCurrentMonthCosts_noActiveLicenses_doesNothing() {
        licenseService.revalueCurrentMonthCosts();

        LocalDateTime now = LocalDateTime.now();
        assertTrue(budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(department.getId(), now.getYear(), now.getMonthValue())
                .isEmpty());
    }

    @Test
    void revalueCurrentMonthCosts_activeLicensesAcrossDepartments_updatesLockedPriceAndCurrentBudgetsOnly() {
        Department secondDept = new Department();
        secondDept.setName("Design");
        secondDept.setDefaultMonthlyLimit(new BigDecimal("10000.00"));
        secondDept = departmentRepository.save(secondDept);

        User secondDeptUser = User.builder()
                .email(new Email("design.reval@teampass.test"))
                .passwordHash("hashed-password")
                .name("Anna")
                .surname("Kralova")
                .personId("DES-REV-001")
                .department(secondDept)
                .build();
        secondDeptUser = userRepository.save(secondDeptUser);

        DepartmentMonthlyBudget historicalBudget = DepartmentMonthlyBudget.builder()
                .department(department)
                .limit(new BigDecimal("10000.00"))
                .spent(new BigDecimal("500.00"))
                .build();
        historicalBudget.setBudgetYear(2025);
        historicalBudget.setBudgetMonth(1);
        historicalBudget = budgetRepository.save(historicalBudget);

        License activeEng = licenseRepository.save(License.builder()
                .user(employee)
                .product(product)
                .lockedPrice(new BigDecimal("500.00"))
                .status(LicenseStatus.ACTIVE)
                .build());
        License releasedEng = licenseRepository.save(License.builder()
                .user(manager)
                .product(product)
                .lockedPrice(new BigDecimal("500.00"))
                .status(LicenseStatus.RELEASED)
                .build());
        License activeDesign = licenseRepository.save(License.builder()
                .user(secondDeptUser)
                .product(product)
                .lockedPrice(new BigDecimal("500.00"))
                .status(LicenseStatus.ACTIVE)
                .build());

        licenseService.revalueCurrentMonthCosts();

        assertEquals(0, new BigDecimal("625.00").compareTo(
                licenseRepository.findById(activeEng.getId()).orElseThrow().getLockedPrice()));
        assertEquals(0, new BigDecimal("625.00").compareTo(
                licenseRepository.findById(activeDesign.getId()).orElseThrow().getLockedPrice()));
        assertEquals(0, new BigDecimal("500.00").compareTo(
                licenseRepository.findById(releasedEng.getId()).orElseThrow().getLockedPrice()));

        LocalDateTime now = LocalDateTime.now();
        DepartmentMonthlyBudget currentEngBudget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(department.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();
        DepartmentMonthlyBudget currentDesignBudget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(secondDept.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();
        DepartmentMonthlyBudget unchangedHistorical = budgetRepository
                .findById(historicalBudget.getId())
                .orElseThrow();

        assertEquals(0, new BigDecimal("625.00").compareTo(currentEngBudget.getSpent()));
        assertEquals(0, new BigDecimal("625.00").compareTo(currentDesignBudget.getSpent()));
        assertEquals(0, new BigDecimal("500.00").compareTo(unchangedHistorical.getSpent()));
    }

    @Test
    void revalueCurrentMonthCosts_revaluedCostExceedsLimit_stillUpdatesSpent() {
        DepartmentMonthlyBudget currentBudget = budgetRepository.save(DepartmentMonthlyBudget.builder()
                .department(department)
                .limit(new BigDecimal("550.00"))
                .spent(new BigDecimal("500.00"))
                .build());

        licenseRepository.save(License.builder()
                .user(employee)
                .product(product)
                .lockedPrice(new BigDecimal("500.00"))
                .status(LicenseStatus.ACTIVE)
                .build());

        licenseService.revalueCurrentMonthCosts();

        DepartmentMonthlyBudget updated = budgetRepository.findById(currentBudget.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("625.00").compareTo(updated.getSpent()));
        assertTrue(updated.getSpent().compareTo(updated.getLimit()) > 0);
    }

    @Test
    void findAllByFilter_nullOrEmptyFilter_returnsAllLicenses() {
        licenseService.issueLicense(employee, product);
        licenseService.issueLicense(manager, product);

        assertEquals(2, licenseService.findAllByFilter(null).size());
        assertEquals(2, licenseService.findAllByFilter(
                new LicenseFilter(null, null, null, null, null, null, null, null, null)).size());
    }

    @Test
    void findAllByFilter_byOwnerProductStatusAndPriceRange_returnsMatchingLicenses() {
        Product secondProduct = new Product();
        secondProduct.setName("Figma");
        secondProduct.setMaxSeatsCount(5);
        secondProduct.setPrice(new Price(Currency.EUR, new BigDecimal("10.00"))); // 250.00 CZK
        secondProduct.setActive(true);
        secondProduct = productRepository.save(secondProduct);

        License empJetbrains = licenseService.issueLicense(employee, product);       // 625.00
        License empFigma = licenseService.issueLicense(employee, secondProduct);   // 250.00
        License mgrJetbrains = licenseService.issueLicense(manager, product);      // 625.00
        licenseService.releaseLicense(mgrJetbrains.getId(), manager.getId());

        List<License> result = licenseService.findAllByFilter(new LicenseFilter(
                employee.getId(),
                new BigDecimal("400.00"),
                new BigDecimal("700.00"),
                null, null, null, null,
                product.getId(),
                LicenseStatus.ACTIVE
        ));

        assertEquals(1, result.size());
        assertEquals(empJetbrains.getId(), result.getFirst().getId());
    }

    @Test
    void findAllByFilter_byAssignedAndReleasedDateRanges_filtersCorrectly() {
        LocalDateTime beforeStart = LocalDateTime.now().minusMinutes(5);
        License active = licenseService.issueLicense(employee, product);
        License released = licenseService.issueLicense(manager, product);
        licenseService.releaseLicense(released.getId(), manager.getId());
        LocalDateTime afterEnd = LocalDateTime.now().plusMinutes(5);

        List<License> assignedInRange = licenseService.findAllByFilter(new LicenseFilter(
                null, null, null,
                afterEnd, beforeStart,
                null, null,
                null, null
        ));
        assertEquals(2, assignedInRange.size());

        List<License> releasedInRange = licenseService.findAllByFilter(new LicenseFilter(
                null, null, null,
                null, null,
                afterEnd, beforeStart,
                null, null
        ));
        assertEquals(1, releasedInRange.size());
        assertEquals(released.getId(), releasedInRange.getFirst().getId());
        assertNotEquals(active.getId(), releasedInRange.getFirst().getId());
    }

    @Test
    void findAllByFilter_invalidDateRanges_throwsIllegalArgumentException() {
        LocalDateTime earlier = LocalDateTime.now().minusDays(2);
        LocalDateTime later = LocalDateTime.now().minusDays(1);

        assertThrows(IllegalArgumentException.class, () ->
                licenseService.findAllByFilter(new LicenseFilter(
                        null, null, null,
                        earlier, later,
                        null, null,
                        null, null
                )));

        assertThrows(IllegalArgumentException.class, () ->
                licenseService.findAllByFilter(new LicenseFilter(
                        null, null, null,
                        null, null,
                        earlier, later,
                        null, null
                )));
    }

    @Test
    void findAllByFilter_invalidPriceRange_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                licenseService.findAllByFilter(new LicenseFilter(
                        null,
                        new BigDecimal("500.00"),
                        new BigDecimal("100.00"),
                        null, null, null, null,
                        null, null
                )));
    }
}
