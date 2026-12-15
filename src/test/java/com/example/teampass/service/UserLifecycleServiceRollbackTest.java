package com.example.teampass.service;

import com.example.teampass.exception.InsufficientBudgetException;
import com.example.teampass.model.department.Department;
import com.example.teampass.model.department.DepartmentMonthlyBudget;
import com.example.teampass.model.license.License;
import com.example.teampass.model.license.LicenseRequest;
import com.example.teampass.model.license.LicenseRequestStatus;
import com.example.teampass.model.product.Currency;
import com.example.teampass.model.product.Price;
import com.example.teampass.model.product.Product;
import com.example.teampass.model.user.Email;
import com.example.teampass.model.user.User;
import com.example.teampass.repository.DepartmentMonthlyBudgetRepository;
import com.example.teampass.repository.DepartmentRepository;
import com.example.teampass.repository.LicenseRepository;
import com.example.teampass.repository.LicenseRequestRepository;
import com.example.teampass.repository.ProductRepository;
import com.example.teampass.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class UserLifecycleServiceRollbackTest {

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

    @Test
    void transferUser_insufficientTargetBudget_rollsBackOldBudgetRefundAndKeepsUserAndPendingRequest() {
        Department sourceDept = new Department();
        sourceDept.setName("SourceDept-" + System.nanoTime());
        sourceDept.setDefaultMonthlyLimit(new BigDecimal("10000.00"));
        sourceDept = departmentRepository.save(sourceDept);

        Department lowBudgetTargetDept = new Department();
        lowBudgetTargetDept.setName("LowTargetDept-" + System.nanoTime());
        lowBudgetTargetDept.setDefaultMonthlyLimit(new BigDecimal("100.00"));
        lowBudgetTargetDept = departmentRepository.save(lowBudgetTargetDept);

        User emp = User.builder()
                .email(new Email("transfer.rb." + System.nanoTime() + "@teampass.test"))
                .passwordHash("hashed-password")
                .name("Tomas")
                .surname("Horak")
                .personId("EMP-TR-RB-" + System.nanoTime())
                .department(sourceDept)
                .build();
        emp = userRepository.save(emp);

        Product expensiveProduct = new Product();
        expensiveProduct.setName("ExpensiveTransferTool-" + System.nanoTime());
        expensiveProduct.setMaxSeatsCount(5);
        expensiveProduct.setPrice(new Price(Currency.EUR, new BigDecimal("25.00")));
        expensiveProduct.setActive(true);
        expensiveProduct = productRepository.save(expensiveProduct);

        Product secondProduct = new Product();
        secondProduct.setName("SecondTransferTool-" + System.nanoTime());
        secondProduct.setMaxSeatsCount(5);
        secondProduct.setPrice(new Price(Currency.EUR, new BigDecimal("10.00")));
        secondProduct.setActive(true);
        secondProduct = productRepository.save(secondProduct);

        License license = licenseService.issueLicense(emp, expensiveProduct);
        LicenseRequest pendingRequest = licenseRequestService.requestLicense(
                emp.getId(), secondProduct.getId(), "Need second tool");

        Long empId = emp.getId();
        Long sourceDeptId = sourceDept.getId();
        Long targetDeptId = lowBudgetTargetDept.getId();
        Long licenseId = license.getId();
        Long requestId = pendingRequest.getId();
        Long expensiveProductId = expensiveProduct.getId();
        Long secondProductId = secondProduct.getId();

        try {
            assertThrows(InsufficientBudgetException.class, () ->
                    userLifecycleService.transferUser(empId, targetDeptId));

            User persistedUser = userRepository.findById(empId).orElseThrow();
            assertEquals(sourceDeptId, persistedUser.getDepartment().getId());

            LicenseRequest persistedRequest = licenseRequestRepository.findById(requestId).orElseThrow();
            assertEquals(LicenseRequestStatus.PENDING, persistedRequest.getStatus());

            LocalDateTime now = LocalDateTime.now();
            DepartmentMonthlyBudget sourceBudget = budgetRepository
                    .findByDepartmentIdAndBudgetYearAndBudgetMonth(sourceDeptId, now.getYear(), now.getMonthValue())
                    .orElseThrow();
            assertEquals(0, new BigDecimal("625.00").compareTo(sourceBudget.getSpent()));

            assertTrue(budgetRepository
                    .findByDepartmentIdAndBudgetYearAndBudgetMonth(targetDeptId, now.getYear(), now.getMonthValue())
                    .isEmpty());
        } finally {
            licenseRequestRepository.deleteById(requestId);
            licenseRepository.deleteById(licenseId);
            budgetRepository.deleteAll(budgetRepository.findAllByDepartmentId(sourceDeptId));
            budgetRepository.deleteAll(budgetRepository.findAllByDepartmentId(targetDeptId));
            productRepository.deleteById(expensiveProductId);
            productRepository.deleteById(secondProductId);
            userRepository.deleteById(empId);
            departmentRepository.deleteById(sourceDeptId);
            departmentRepository.deleteById(targetDeptId);
        }
    }
}
