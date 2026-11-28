package com.example.teampass.service;

import com.example.teampass.dto.CreateDepartmentRequest;
import com.example.teampass.dto.UpdateDepartmentRequest;
import com.example.teampass.exception.AlreadyExistsException;
import com.example.teampass.model.department.Department;
import com.example.teampass.repository.DepartmentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class DepartmentServiceTest {

    @Autowired
    private DepartmentService departmentService;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Test
    void createDepartment_validInput_savesDepartment() {
        CreateDepartmentRequest request = new CreateDepartmentRequest("Engineering", new BigDecimal("50000.00"));

        Department created = departmentService.createDepartment(request);

        assertNotNull(created.getId());
        assertEquals("Engineering", created.getName());
        assertEquals(0, new BigDecimal("50000.00").compareTo(created.getDefaultMonthlyLimit()));
        assertTrue(departmentRepository.existsById(created.getId()));
    }

    @Test
    void createDepartment_duplicateName_throwsAlreadyExistsException() {
        departmentService.createDepartment(new CreateDepartmentRequest("Engineering", new BigDecimal("50000.00")));

        assertThrows(AlreadyExistsException.class, () ->
                departmentService.createDepartment(new CreateDepartmentRequest("Engineering", new BigDecimal("10000.00"))));
    }

    @Test
    void getDepartmentOrThrow_byId_found_returnsDepartment() {
        Department created = departmentService.createDepartment(
                new CreateDepartmentRequest("Design", new BigDecimal("20000.00")));

        Department found = departmentService.getDepartmentOrThrow(created.getId());

        assertEquals(created.getId(), found.getId());
        assertEquals("Design", found.getName());
    }

    @Test
    void getDepartmentOrThrow_byId_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                departmentService.getDepartmentOrThrow(999999L));
    }

    @Test
    void getDepartmentOrThrow_byName_found_returnsDepartment() {
        Department created = departmentService.createDepartment(
                new CreateDepartmentRequest("Product", new BigDecimal("30000.00")));

        Department found = departmentService.getDepartmentOrThrow("Product");

        assertEquals(created.getId(), found.getId());
    }

    @Test
    void getDepartmentOrThrow_byName_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                departmentService.getDepartmentOrThrow("NonExistent"));
    }

    @Test
    void updateDepartment_validFields_updatesNameAndLimit() {
        Department created = departmentService.createDepartment(
                new CreateDepartmentRequest("Marketing", new BigDecimal("15000.00")));

        Department updated = departmentService.updateDepartment(
                created.getId(),
                new UpdateDepartmentRequest("Growth", new BigDecimal("25000.00")));

        assertEquals("Growth", updated.getName());
        assertEquals(0, new BigDecimal("25000.00").compareTo(updated.getDefaultMonthlyLimit()));
    }

    @Test
    void updateDepartment_partialUpdate_updatesOnlyNonNullFields() {
        Department created = departmentService.createDepartment(
                new CreateDepartmentRequest("Sales", new BigDecimal("12000.00")));

        Department updated = departmentService.updateDepartment(
                created.getId(),
                new UpdateDepartmentRequest(null, new BigDecimal("18000.00")));

        assertEquals("Sales", updated.getName());
        assertEquals(0, new BigDecimal("18000.00").compareTo(updated.getDefaultMonthlyLimit()));
    }

    @Test
    void updateDepartment_emptyRequest_returnsUnchangedDepartment() {
        Department created = departmentService.createDepartment(
                new CreateDepartmentRequest("HR", new BigDecimal("10000.00")));

        Department updated = departmentService.updateDepartment(
                created.getId(),
                new UpdateDepartmentRequest(null, null));

        assertEquals("HR", updated.getName());
        assertEquals(0, new BigDecimal("10000.00").compareTo(updated.getDefaultMonthlyLimit()));
    }

    @Test
    void updateDepartment_sameName_keepsNameAndUpdatesLimit() {
        Department created = departmentService.createDepartment(
                new CreateDepartmentRequest("Finance", new BigDecimal("40000.00")));

        Department updated = departmentService.updateDepartment(
                created.getId(),
                new UpdateDepartmentRequest("Finance", new BigDecimal("45000.00")));

        assertEquals("Finance", updated.getName());
        assertEquals(0, new BigDecimal("45000.00").compareTo(updated.getDefaultMonthlyLimit()));
    }

    @Test
    void updateDepartment_duplicateName_throwsAlreadyExistsException() {
        departmentService.createDepartment(new CreateDepartmentRequest("Legal", new BigDecimal("10000.00")));
        Department second = departmentService.createDepartment(
                new CreateDepartmentRequest("Support", new BigDecimal("10000.00")));

        assertThrows(AlreadyExistsException.class, () ->
                departmentService.updateDepartment(
                        second.getId(),
                        new UpdateDepartmentRequest("Legal", null)));
    }

    @Test
    void updateDepartment_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                departmentService.updateDepartment(999999L, new UpdateDepartmentRequest("NewName", null)));
    }

    @Test
    void deleteDepartment_existing_deletesDepartment() {
        Department created = departmentService.createDepartment(
                new CreateDepartmentRequest("TempDept", new BigDecimal("5000.00")));

        boolean deleted = departmentService.deleteDepartment(created.getId());

        assertTrue(deleted);
        assertFalse(departmentRepository.existsById(created.getId()));
    }

    @Test
    void deleteDepartment_notFound_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                departmentService.deleteDepartment(999999L));
    }
}
