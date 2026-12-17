package com.example.teampass.config;

import com.example.teampass.repository.CategoryRepository;
import com.example.teampass.repository.DepartmentRepository;
import com.example.teampass.repository.LicenseRepository;
import com.example.teampass.repository.LicenseRequestRepository;
import com.example.teampass.repository.ProductRepository;
import com.example.teampass.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("demo")
@Transactional
class DemoDataSeederTest {

    @Autowired
    private DemoDataSeeder demoDataSeeder;
    @Autowired
    private DepartmentRepository departmentRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private LicenseRepository licenseRepository;
    @Autowired
    private LicenseRequestRepository licenseRequestRepository;

    @Test
    void demoProfile_seedsInitialDataIdempotently() {
        assertEquals(2, departmentRepository.count());
        assertEquals(4, userRepository.count());
        assertEquals(3, categoryRepository.count());
        assertEquals(3, productRepository.count());
        assertEquals(1, licenseRepository.count());
        assertEquals(1, licenseRequestRepository.count());

        // Re-running should not duplicate records
        demoDataSeeder.run();

        assertEquals(2, departmentRepository.count());
        assertEquals(4, userRepository.count());
    }
}
