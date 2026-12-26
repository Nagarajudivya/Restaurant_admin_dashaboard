package com.restaurantqr.staff.controller;

import com.restaurantqr.common.ActiveRequest;
import com.restaurantqr.staff.dto.CreateStaffRequest;
import com.restaurantqr.staff.dto.ResetPasswordRequest;
import com.restaurantqr.staff.dto.StaffResponse;
import com.restaurantqr.staff.service.StaffService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Owners only: the class-level rule covers every method. */
@RestController
@RequestMapping("/api/v1/restaurants/{restaurantId}/staff")
@PreAuthorize("@restaurantAccess.isOwner(#restaurantId)")
@RequiredArgsConstructor
public class StaffController {

    private final StaffService staffService;

    @GetMapping
    public List<StaffResponse> list(@PathVariable Long restaurantId) {
        return staffService.list(restaurantId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StaffResponse create(@PathVariable Long restaurantId, @Valid @RequestBody CreateStaffRequest request) {
        return staffService.create(restaurantId, request);
    }

    @PatchMapping("/{staffId}")
    public StaffResponse setActive(@PathVariable Long restaurantId, @PathVariable Long staffId,
                                   @Valid @RequestBody ActiveRequest request) {
        return staffService.setActive(restaurantId, staffId, request.active());
    }

    @PostMapping("/{staffId}/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@PathVariable Long restaurantId, @PathVariable Long staffId,
                              @Valid @RequestBody ResetPasswordRequest request) {
        staffService.resetPassword(restaurantId, staffId, request.temporaryPassword());
    }
}
