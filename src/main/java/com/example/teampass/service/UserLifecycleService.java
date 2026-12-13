package com.example.teampass.service;

import com.example.teampass.model.license.LicenseRequest;
import com.example.teampass.model.license.LicenseRequestStatus;
import com.example.teampass.model.user.User;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserLifecycleService {

    private final UserService userService;
    private final DepartmentService departmentService;
    private final LicenseService licenseService;
    private final LicenseRequestService licenseRequestService;

    @Transactional
    public void offboardUser(@NonNull Long userId) {
        User user = userService.getActiveUserOrThrow(userId);

        licenseService.revokeAllActiveLicensesForUser(userId);
        licenseRequestService.cancelAllPendingRequestsForUser(userId);

        user.setActive(false);
        userService.save(user);
    }
}
