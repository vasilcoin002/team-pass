package com.example.teampass.service;

import com.example.teampass.dto.LicenseFilter;
import com.example.teampass.exception.*;
import com.example.teampass.model.department.Department;
import com.example.teampass.model.department.DepartmentMonthlyBudget;
import com.example.teampass.model.license.License;
import com.example.teampass.model.license.LicenseRequest;
import com.example.teampass.model.license.LicenseRequestStatus;
import com.example.teampass.model.license.LicenseStatus;
import com.example.teampass.model.product.Product;
import com.example.teampass.model.user.User;
import com.example.teampass.repository.DepartmentMonthlyBudgetRepository;
import com.example.teampass.repository.LicenseRepository;
import com.example.teampass.repository.LicenseRequestRepository;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class LicenseService {

    private final ExchangeRateService exchangeRateService;
    private final UserService userService;
    private final ProductService productService;

    private final LicenseRepository licenseRepository;
    private final LicenseRequestRepository licenseRequestRepository;
    private final DepartmentMonthlyBudgetRepository budgetRepository;


    @Transactional(readOnly = true)
    public License getLicenseOrThrow(@NonNull Long licenseId) {
        Optional<License> optionalLicense = licenseRepository.findById(licenseId);
        return optionalLicense.orElseThrow(
                () -> new IllegalArgumentException("License with id " + licenseId + " not found")
        );
    }

    @Transactional(readOnly = true)
    public License getActiveLicenseOrThrow(@NonNull Long licenseId) {
        License license = getLicenseOrThrow(licenseId);

        if (license.getStatus() != LicenseStatus.ACTIVE) {
            throw new InvalidLicenseStateException("License must be of status " + LicenseStatus.ACTIVE.name());
        }

        return license;
    }

    @Transactional(readOnly = true)
    public List<License> getAllProductActiveLicenses(@NonNull Long productId) {
        return licenseRepository.findAllProductActiveLicenses(productId);
    }

    @Transactional
    public License issueLicense(@NonNull User user, @NonNull  Product product) {
        if (!user.isActive()) {
            throw new InactiveUserException("User is not active anymore");
        }

        if (!product.isActive()) {
            throw new InactiveProductException("Product is not active anymore");
        }

        long currentSeatsCount = licenseRepository.countByProductIdAndStatus(
                product.getId(), LicenseStatus.ACTIVE
        );
        if (product.getMaxSeatsCount() != null && currentSeatsCount >= product.getMaxSeatsCount()) {
            throw new NoAvailableSeatsException("There are no available seats left for the product " + product.getName());
        }

        boolean alreadyHasActiveLicense
                = licenseRepository.existsByUserIdAndProductIdAndStatus(
                        user.getId(), product.getId(), LicenseStatus.ACTIVE
                );
        if (alreadyHasActiveLicense) {
            throw new DuplicateLicenseRequestException("User already has license for the product " + product.getName());
        }

        DepartmentMonthlyBudget budget = getCurrentDepartmentMonthlyBudgetOrElseGet(user.getDepartment());
        BigDecimal czkProductCost = exchangeRateService.convertToCzk(product.getPrice());

        if (czkProductCost.compareTo(budget.getLimit().subtract(budget.getSpent())) > 0) {
            throw new InsufficientBudgetException(
                "Department budget is insufficient to issue licence for product " + product.getName()
                    + " to user " + user.getEmail().value()
            );
        }

        budget.allocate(czkProductCost);
        budgetRepository.save(budget);

        return licenseRepository.save(
            License.builder()
                .user(user)
                .product(product)
                .lockedPrice(czkProductCost)
                .status(LicenseStatus.ACTIVE)
            .build()
        );
    }

    @Transactional(readOnly = true)
    public List<License> findAllByFilter(LicenseFilter filter) {
        return licenseRepository.findByFilter(filter);
    }

    @Transactional
    public License issueLicense(@NonNull LicenseRequest licenseRequest) {
        return issueLicense(licenseRequest.getUser(), licenseRequest.getProduct());
    }

    @Transactional
    public License acquireLicenseForSelf(@NonNull Long managerId, @NonNull Long productId) {
        User manager = userService.getActiveManagerOrThrow(managerId);
        Product product = productService.getActiveProductOrThrow(productId);

        Optional<LicenseRequest> optionalLicenseRequest = licenseRequestRepository.findUserPendingRequest(
                manager.getEmail().value(), product.getName()
        );
        if (optionalLicenseRequest.isPresent()) {
            LicenseRequest licenseRequest = optionalLicenseRequest.get();
            licenseRequest.setStatus(LicenseRequestStatus.CANCELLED);
            licenseRequestRepository.save(licenseRequest);
        }

        return issueLicense(manager, product);
    }

    @Transactional
    public License releaseLicense(@NonNull Long licenseId, @NonNull Long userId) {
        User user = userService.getActiveUserOrThrow(userId);
        License license = getLicenseOrThrow(licenseId);

        if (!license.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException(
                    "License with id " + licenseId + " can't be accessed by user " + user.getEmail().value()
            );
        }

        if (license.getStatus() != LicenseStatus.ACTIVE) {
            throw new InvalidLicenseStateException(
                    "License must be of status " + LicenseStatus.ACTIVE.name() + " to release it"
            );
        }

        refundBudgetForLicense(license);

        license.setStatus(LicenseStatus.RELEASED);
        license.setReleasedAt(LocalDateTime.now());

        license = licenseRepository.save(license);
        return license;
    }

    @Transactional
    public License revokeLicense(@NonNull Long licenseId, @NonNull Long managerId) {
        User manager = userService.getActiveManagerOrThrow(managerId);
        License license = getLicenseOrThrow(licenseId);

        if (!manager.getDepartment().getId().equals(license.getUser().getDepartment().getId())) {
            throw new AccessDeniedException(
                    "Manager has to be from the department " + license.getUser().getDepartment().getName()
            );
        }

        if (license.getStatus() != LicenseStatus.ACTIVE) {
            throw new InvalidLicenseStateException(
                    "License must be of status " + LicenseStatus.ACTIVE.name() + " to revoke it"
            );
        }

        refundBudgetForLicense(license);

        license.setStatus(LicenseStatus.REVOKED);
        license.setReleasedAt(LocalDateTime.now());

        license = licenseRepository.save(license);
        return license;
    }

    @Transactional
    public void revokeAllActiveLicensesForUser(@NonNull Long userId) {
        User user = userService.getActiveUserOrThrow(userId);

        List<License> activeLicenses = licenseRepository.findAllUserActiveLicenses(userId);
        if (activeLicenses.isEmpty()) return;

        BigDecimal totalExpenses = activeLicenses.stream()
                .map(License::getLockedPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        DepartmentMonthlyBudget budget = getCurrentDepartmentMonthlyBudgetOrElseGet(user.getDepartment());
        budget.refund(totalExpenses);
        budgetRepository.save(budget);

        LocalDateTime now = LocalDateTime.now();
        activeLicenses.forEach(license -> {
            license.setStatus(LicenseStatus.REVOKED);
            license.setReleasedAt(now);
        });
        licenseRepository.saveAll(activeLicenses);
    }

    @Transactional
    public void transferAllUserLicensesCostToDepartment(@NonNull User user, @NonNull Department targetDepartment) {
        List<License> licenses = licenseRepository.findAllUserActiveLicenses(user.getId());

        if (licenses.isEmpty()) return;

        BigDecimal totalCost = BigDecimal.ZERO;
        for (License license : licenses) {
            totalCost = totalCost.add(license.getLockedPrice());
        }

        DepartmentMonthlyBudget currDepartmentBudget = getCurrentDepartmentMonthlyBudgetOrElseGet(user.getDepartment());
        currDepartmentBudget.refund(totalCost);

        DepartmentMonthlyBudget targetDepartmentBudget = getCurrentDepartmentMonthlyBudgetOrElseGet(targetDepartment);
        targetDepartmentBudget.allocate(totalCost);
        budgetRepository.save(currDepartmentBudget);
        budgetRepository.save(targetDepartmentBudget);
    }

    private void refundBudgetForLicense(@NonNull License license) {
        DepartmentMonthlyBudget budget = getCurrentDepartmentMonthlyBudgetOrElseGet(license.getUser().getDepartment());
        budget.refund(license.getLockedPrice());
        budgetRepository.save(budget);
    }

    @Transactional
    public void revokeAllActiveLicensesForProduct(@NonNull Long productId) {
        List<License> activeLicenses = getAllProductActiveLicenses(productId);

        // <departmentId, refundAmount>
        Map<Long, BigDecimal> refundsByDepartmentId = new HashMap<>();
        Map<Long, Department> departmentsById = new HashMap<>();

        for (License license : activeLicenses) {
            Department department = license.getUser().getDepartment();
            departmentsById.putIfAbsent(department.getId(), department);
            refundsByDepartmentId.merge(department.getId(), license.getLockedPrice(), BigDecimal::add);
        }

        Set<DepartmentMonthlyBudget> budgets = new HashSet<>();

        for (Long departmentId : refundsByDepartmentId.keySet()) {
            Department department = departmentsById.get(departmentId);
            DepartmentMonthlyBudget budget = getCurrentDepartmentMonthlyBudgetOrElseGet(department);
            budget.refund(refundsByDepartmentId.get(departmentId));
            budgets.add(budget);
        }

        budgetRepository.saveAll(budgets);

        LocalDateTime now = LocalDateTime.now();
        for (License license : activeLicenses) {
            license.setStatus(LicenseStatus.REVOKED);
            license.setReleasedAt(now);
        }
        licenseRepository.saveAll(activeLicenses);
    }

    @Transactional
    public void revalueCurrentMonthCosts() {
        List<License> activeLicenses = licenseRepository.findAllActiveLicenses();
        if (activeLicenses.isEmpty()) {
            return;
        }

        Map<Long, BigDecimal> czkPriceByProductId = new HashMap<>();
        Map<Long, BigDecimal> costsByDepartmentId = new HashMap<>();
        Map<Long, Department> departmentsById = new HashMap<>();

        for (License license : activeLicenses) {
            Product product = license.getProduct();
            BigDecimal productCzkPrice = czkPriceByProductId.computeIfAbsent(
                    product.getId(),
                    id -> exchangeRateService.convertToCzk(product.getPrice())
            );
            license.setLockedPrice(productCzkPrice);

            Department department = license.getUser().getDepartment();
            departmentsById.putIfAbsent(department.getId(), department);
            costsByDepartmentId.merge(department.getId(), productCzkPrice, BigDecimal::add);
        }

        Set<DepartmentMonthlyBudget> updatedBudgets = new HashSet<>();
        for (Map.Entry<Long, BigDecimal> entry : costsByDepartmentId.entrySet()) {
            Department department = departmentsById.get(entry.getKey());
            DepartmentMonthlyBudget budget = getCurrentDepartmentMonthlyBudgetOrElseGet(department);
            budget.setSpent(entry.getValue());
            updatedBudgets.add(budget);
        }

        budgetRepository.saveAll(updatedBudgets);
        licenseRepository.saveAll(activeLicenses);
    }

    private DepartmentMonthlyBudget getCurrentDepartmentMonthlyBudgetOrElseGet(@NonNull Department department) {
        LocalDateTime now = LocalDateTime.now();
        Optional<DepartmentMonthlyBudget> optionalBudget
            = budgetRepository.findByDepartmentIdAndBudgetYearAndBudgetMonth(
                    department.getId(), now.getYear(), now.getMonthValue()
            );

        return optionalBudget.orElseGet(
                () -> budgetRepository.save(
                        DepartmentMonthlyBudget.builder()
                                .department(department)
                                .limit(department.getDefaultMonthlyLimit())
                                .spent(licenseRepository.sumActiveLockedPriceByDepartmentId(department.getId()))
                        .build()
                )
        );
    }
}
