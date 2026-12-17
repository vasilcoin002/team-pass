package com.example.teampass.repository;

import com.example.teampass.model.license.License;
import com.example.teampass.model.license.LicenseStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface LicenseRepository extends JpaRepository<License, Long>, LicenseRepositoryCustom {

    long countByProductIdAndStatus(Long productId, LicenseStatus status);
    boolean existsByUserIdAndProductIdAndStatus(
            Long userId, Long productId, LicenseStatus status);

    @Query("""
        SELECT COALESCE(SUM(l.lockedPrice), 0) FROM License l
        WHERE l.user.department.id = :departmentId
          AND l.status = com.example.teampass.model.license.LicenseStatus.ACTIVE
    """)
    BigDecimal sumActiveLockedPriceByDepartmentId(@Param("departmentId") Long departmentId);

    @Query("""
        SELECT l FROM License l
        WHERE l.user.email.value = :email
          AND l.product.name = :productName
          AND l.status = com.example.teampass.model.license.LicenseStatus.ACTIVE
    """)
    Optional<License> findUserActiveLicense(
            @Param("email") String userEmail,
            @Param("productName") String productName
    );

    @Query("""
        SELECT l FROM License l
        WHERE l.user.id = :userId
          AND l.product.id = :productId
          AND l.status = com.example.teampass.model.license.LicenseStatus.ACTIVE
    """)
    Optional<License> findUserActiveLicense(
            @Param("userId") Long userId,
            @Param("productId") Long productId
    );

    @Query("""
        SELECT l FROM License l
        WHERE l.user.email.value = :email
          AND l.status = com.example.teampass.model.license.LicenseStatus.ACTIVE
    """)
    List<License> findAllUserActiveLicenses(@Param("email") String userEmail);

    @Query("""
        SELECT l FROM License l
        WHERE l.user.id = :userId
          AND l.status = com.example.teampass.model.license.LicenseStatus.ACTIVE
    """)
    List<License> findAllUserActiveLicenses(@Param("userId") Long userId);


    @Query("""
        SELECT l FROM License l
        WHERE l.user.department.id = :departmentId
          AND l.status = com.example.teampass.model.license.LicenseStatus.ACTIVE
    """)
    List<License> findAllDepartmentActiveLicenses(@Param("departmentId") Long departmentId);

    @Query("""
        SELECT l FROM License l
        WHERE l.product.name = :productName
          AND l.status = com.example.teampass.model.license.LicenseStatus.ACTIVE
    """)
    List<License> findAllProductActiveLicenses(@Param("productName") String productName);

    @Query("""
        SELECT l FROM License l
        WHERE l.product.id = :productId
          AND l.status = com.example.teampass.model.license.LicenseStatus.ACTIVE
    """)
    List<License> findAllProductActiveLicenses(@Param("productId") Long productId);

    @Query("""
        SELECT l FROM License l
        WHERE l.status = com.example.teampass.model.license.LicenseStatus.ACTIVE
    """)
    List<License> findAllActiveLicenses();
}
