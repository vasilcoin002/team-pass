package com.example.teampass.service;

import com.example.teampass.exception.InactiveUserException;
import com.example.teampass.exception.InsufficientBudgetException;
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
class UserLifecycleServiceTest {

    @Autowired
    private UserLifecycleService userLifecycleService;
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
    private User employee;
    private User manager;
    private Product jetbrains;
    private Product figma;
    private Product github;
    private Product aws;

    @BeforeEach
    void setUp() {
        engineering = new Department();
        engineering.setName("Engineering");
        engineering.setDefaultMonthlyLimit(new BigDecimal("10000.00"));
        engineering = departmentRepository.save(engineering);

        employee = saveUser("emp.off@teampass.test", "OFF-EMP-1", engineering, Role.EMPLOYEE);
        manager = saveUser("mgr.off@teampass.test", "OFF-MGR-1", engineering, Role.DEPARTMENT_MANAGER);

        jetbrains = saveProduct("JetBrains", 1, new Price(Currency.EUR, new BigDecimal("25.00")));
        figma = saveProduct("Figma", 5, new Price(Currency.EUR, new BigDecimal("15.00")));
        github = saveProduct("GitHub", 5, new Price(Currency.USD, new BigDecimal("20.00")));
        aws = saveProduct("AWS", 5, new Price(Currency.USD, new BigDecimal("50.00")));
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

    private Product saveProduct(String name, Integer maxSeatsCount, Price price) {
        Product product = new Product();
        product.setName(name);
        product.setMaxSeatsCount(maxSeatsCount);
        product.setPrice(price);
        product.setActive(true);
        return productRepository.save(product);
    }

    @Test
    void offboardUser_withActiveLicensesAndPendingRequests_deactivatesRevokesRefundsAndCancels() {
        License active1 = licenseService.issueLicense(employee, jetbrains);
        License active2 = licenseService.issueLicense(employee, figma);

        License released = licenseService.issueLicense(employee, github);
        licenseService.releaseLicense(released.getId(), employee.getId());

        LicenseRequest pendingRequest = licenseRequestService.requestLicense(
                employee.getId(), aws.getId(), "Need AWS");
        LicenseRequest deniedRequest = licenseRequestService.requestLicense(
                employee.getId(), github.getId(), "Need GitHub again");
        licenseRequestService.rejectRequest(deniedRequest.getId(), manager.getId());

        userLifecycleService.offboardUser(employee.getId());

        User updatedUser = userRepository.findById(employee.getId()).orElseThrow();
        assertFalse(updatedUser.isActive());

        License updatedActive1 = licenseRepository.findById(active1.getId()).orElseThrow();
        License updatedActive2 = licenseRepository.findById(active2.getId()).orElseThrow();
        License updatedReleased = licenseRepository.findById(released.getId()).orElseThrow();

        assertEquals(LicenseStatus.REVOKED, updatedActive1.getStatus());
        assertNotNull(updatedActive1.getReleasedAt());
        assertEquals(LicenseStatus.REVOKED, updatedActive2.getStatus());
        assertNotNull(updatedActive2.getReleasedAt());
        assertEquals(LicenseStatus.RELEASED, updatedReleased.getStatus());

        LicenseRequest updatedPending = licenseRequestRepository.findById(pendingRequest.getId()).orElseThrow();
        LicenseRequest updatedDenied = licenseRequestRepository.findById(deniedRequest.getId()).orElseThrow();
        assertEquals(LicenseRequestStatus.CANCELLED, updatedPending.getStatus());
        assertEquals(LicenseRequestStatus.DENIED, updatedDenied.getStatus());

        LocalDateTime now = LocalDateTime.now();
        DepartmentMonthlyBudget budget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(engineering.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(budget.getSpent()));

        // Seat for JetBrains (maxSeatsCount = 1) is now free for another user
        License managerLicense = licenseService.acquireLicenseForSelf(manager.getId(), jetbrains.getId());
        assertEquals(LicenseStatus.ACTIVE, managerLicense.getStatus());
    }

    @Test
    void offboardUser_noLicensesOrRequests_deactivatesUserCleanly() {
        userLifecycleService.offboardUser(employee.getId());

        User updated = userRepository.findById(employee.getId()).orElseThrow();
        assertFalse(updated.isActive());
    }

    @Test
    void offboardUser_alreadyInactive_throwsInactiveUserException() {
        userLifecycleService.offboardUser(employee.getId());

        assertThrows(InactiveUserException.class, () ->
                userLifecycleService.offboardUser(employee.getId()));
    }

    @Test
    void offboardUser_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                userLifecycleService.offboardUser(999999L));
    }

    @Test
    void transferUser_withActiveLicensesAndPendingRequests_movesDepartmentTransfersBudgetsAndCancelsPending() {
        Department design = new Department();
        design.setName("Design");
        design.setDefaultMonthlyLimit(new BigDecimal("10000.00"));
        design = departmentRepository.save(design);

        License active1 = licenseService.issueLicense(employee, jetbrains); // 625.00
        License active2 = licenseService.issueLicense(employee, figma);     // 375.00

        License released = licenseService.issueLicense(employee, github);   // 440.00, then released
        licenseService.releaseLicense(released.getId(), employee.getId());

        LicenseRequest pendingRequest = licenseRequestService.requestLicense(
                employee.getId(), aws.getId(), "Need AWS");
        LicenseRequest deniedRequest = licenseRequestService.requestLicense(
                employee.getId(), github.getId(), "Need GitHub again");
        licenseRequestService.rejectRequest(deniedRequest.getId(), manager.getId());

        userLifecycleService.transferUser(employee.getId(), design.getId());

        User updatedUser = userRepository.findById(employee.getId()).orElseThrow();
        assertEquals(design.getId(), updatedUser.getDepartment().getId());

        assertEquals(LicenseStatus.ACTIVE, licenseRepository.findById(active1.getId()).orElseThrow().getStatus());
        assertEquals(LicenseStatus.ACTIVE, licenseRepository.findById(active2.getId()).orElseThrow().getStatus());
        assertEquals(LicenseStatus.RELEASED, licenseRepository.findById(released.getId()).orElseThrow().getStatus());

        assertEquals(LicenseRequestStatus.CANCELLED,
                licenseRequestRepository.findById(pendingRequest.getId()).orElseThrow().getStatus());
        assertEquals(LicenseRequestStatus.DENIED,
                licenseRequestRepository.findById(deniedRequest.getId()).orElseThrow().getStatus());

        LocalDateTime now = LocalDateTime.now();
        DepartmentMonthlyBudget sourceBudget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(engineering.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();
        DepartmentMonthlyBudget targetBudget = budgetRepository
                .findByDepartmentIdAndBudgetYearAndBudgetMonth(design.getId(), now.getYear(), now.getMonthValue())
                .orElseThrow();

        assertEquals(0, BigDecimal.ZERO.compareTo(sourceBudget.getSpent()));
        assertEquals(0, new BigDecimal("1000.00").compareTo(targetBudget.getSpent()));
    }

    @Test
    void transferUser_noActiveLicenses_movesDepartmentCleanly() {
        Department design = new Department();
        design.setName("Design");
        design.setDefaultMonthlyLimit(new BigDecimal("5000.00"));
        design = departmentRepository.save(design);

        userLifecycleService.transferUser(employee.getId(), design.getId());

        User updatedUser = userRepository.findById(employee.getId()).orElseThrow();
        assertEquals(design.getId(), updatedUser.getDepartment().getId());
    }

    @Test
    void transferUser_insufficientTargetBudget_throwsInsufficientBudgetException() {
        Department lowBudgetDept = new Department();
        lowBudgetDept.setName("LowBudget");
        lowBudgetDept.setDefaultMonthlyLimit(new BigDecimal("100.00"));
        lowBudgetDept = departmentRepository.save(lowBudgetDept);

        licenseService.issueLicense(employee, jetbrains); // 625.00

        Long targetDeptId = lowBudgetDept.getId();
        assertThrows(InsufficientBudgetException.class, () ->
                userLifecycleService.transferUser(employee.getId(), targetDeptId));
    }

    @Test
    void transferUser_sameDepartment_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                userLifecycleService.transferUser(employee.getId(), engineering.getId()));
    }

    @Test
    void transferUser_inactiveUser_throwsInactiveUserException() {
        Department design = new Department();
        design.setName("Design");
        design.setDefaultMonthlyLimit(new BigDecimal("5000.00"));
        design = departmentRepository.save(design);

        employee.setActive(false);
        userRepository.save(employee);

        Long targetDeptId = design.getId();
        assertThrows(InactiveUserException.class, () ->
                userLifecycleService.transferUser(employee.getId(), targetDeptId));
    }

    @Test
    void transferUser_targetDepartmentNotFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                userLifecycleService.transferUser(employee.getId(), 999999L));
    }
}
