package com.restaurantqr.staff.dto;

import com.restaurantqr.auth.dto.ValidPassword;

public record ResetPasswordRequest(@ValidPassword String temporaryPassword) {
}
