package com.example.teampass.service;

import com.example.teampass.model.product.Product;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductLifecycleService {

    private final ProductService productService;
    private final LicenseService licenseService;
    private final LicenseRequestService licenseRequestService;

    @Transactional
    public void activateProduct(@NonNull Long productId) {
        Product product = productService.getProductOrThrow(productId);
        product.setActive(true);
        productService.save(product);
    }

    @Transactional
    public void deactivateProduct(@NonNull Long productId) {
        Product product = productService.getActiveProductOrThrow(productId);

        product.setActive(false);
        productService.save(product);
        licenseService.revokeAllActiveLicensesForProduct(productId);
        licenseRequestService.cancelAllPendingRequestsForProduct(productId);
    }
}
