package com.restaurantqr.staff;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.restaurantqr.ApiIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

class StaffManagementTest extends ApiIntegrationTest {

    @Test
    void newStaffMustReplaceTheTemporaryPasswordFirst() throws Exception {
        Account owner = newOwner();
        String email = newEmail();
        createStaff(owner, email);
        Account staff = new Account(email, login(email, "temporary-pass"), 0, owner.restaurantId());

        get(staff, "/api/v1/auth/me").andExpect(jsonPath("$.mustChangePassword").value(true));
        get(staff, owner.restaurantUrl()).andExpect(status().isForbidden());
        call(staff, HttpMethod.POST, "/api/v1/auth/change-password",
                "{\"currentPassword\":\"temporary-pass\",\"newPassword\":\"my-own-password\"}")
                .andExpect(status().isNoContent());

        Account updated = new Account(email, login(email, "my-own-password"), 0, owner.restaurantId());
        get(updated, owner.restaurantUrl()).andExpect(status().isOk());
    }

    @Test
    void deactivatedStaffLoseAccessAndCanReturn() throws Exception {
        Account owner = newOwner();
        Account staff = newStaff(owner);
        String url = owner.restaurantUrl() + "/staff/" + membershipId(staff);

        call(owner, HttpMethod.PATCH, url, "{\"active\":false}").andExpect(jsonPath("$.active").value(false));
        get(staff, owner.restaurantUrl()).andExpect(status().isNotFound());
        call(owner, HttpMethod.PATCH, url, "{\"active\":true}").andExpect(status().isOk());
        get(staff, owner.restaurantUrl()).andExpect(status().isOk());
    }

    @Test
    void resetPasswordReplacesTheOldOne() throws Exception {
        Account owner = newOwner();
        Account staff = newStaff(owner);
        reset(owner, staff).andExpect(status().isNoContent());
        tryLogin(staff.email(), PASSWORD).andExpect(status().isUnauthorized());
        tryLogin(staff.email(), "another-temp-pass").andExpect(jsonPath("$.user.mustChangePassword").value(true));
    }

    @Test
    void ownerCannotTakeOverAnAccountUsedElsewhere() throws Exception {
        Account owner = newOwner();
        Account staff = newStaff(owner);
        call(staff, HttpMethod.POST, "/api/v1/restaurants", "{\"name\":\"Own Place\"}").andExpect(status().isCreated());
        reset(owner, staff).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SHARED_ACCOUNT"));
    }

    @Test
    void ownersCannotBeDeactivatedAndEmailsStayUnique() throws Exception {
        Account owner = newOwner();
        call(owner, HttpMethod.PATCH, owner.restaurantUrl() + "/staff/" + membershipId(owner), "{\"active\":false}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OWNER_ACCOUNT"));
        call(owner, HttpMethod.POST, owner.restaurantUrl() + "/staff",
                "{\"fullName\":\"Copy\",\"email\":\"%s\",\"temporaryPassword\":\"temporary-pass\"}".formatted(owner.email()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMAIL_IN_USE"));
    }

    private void createStaff(Account owner, String email) throws Exception {
        call(owner, HttpMethod.POST, owner.restaurantUrl() + "/staff",
                "{\"fullName\":\"Ravi K\",\"email\":\"%s\",\"temporaryPassword\":\"temporary-pass\"}".formatted(email))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("STAFF"));
    }

    private org.springframework.test.web.servlet.ResultActions reset(Account owner, Account staff) throws Exception {
        return call(owner, HttpMethod.POST, owner.restaurantUrl() + "/staff/" + membershipId(staff) + "/reset-password",
                "{\"temporaryPassword\":\"another-temp-pass\"}");
    }

    private Integer membershipId(Account account) {
        return jdbc.queryForObject("SELECT id FROM restaurant_users WHERE user_id = ? AND restaurant_id = ?",
                Integer.class, account.userId(), account.restaurantId());
    }
}
