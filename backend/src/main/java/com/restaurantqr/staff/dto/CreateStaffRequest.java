package com.restaurantqr.staff.dto;

import com.restaurantqr.auth.dto.ValidPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateStaffRequest(
        @NotBlank @Size(min = 2, max = 120) String fullName,
        @NotBlank @Email @Size(max = 255) String email,
        @ValidPassword String temporaryPassword) {
}
