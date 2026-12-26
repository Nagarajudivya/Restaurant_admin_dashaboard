package com.restaurantqr.restaurant.controller;

import com.restaurantqr.common.storage.ImageUploadService;
import com.restaurantqr.restaurant.dto.RestaurantRequest;
import com.restaurantqr.restaurant.dto.RestaurantResponse;
import com.restaurantqr.restaurant.dto.SettingsDto;
import com.restaurantqr.restaurant.dto.WorkingHoursDto;
import com.restaurantqr.restaurant.service.RestaurantService;
import com.restaurantqr.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/restaurants")
@RequiredArgsConstructor
public class RestaurantController {

    private static final String MEMBER = "@restaurantAccess.isMember(#restaurantId)";
    private static final String OWNER = "@restaurantAccess.isOwner(#restaurantId)";

    private final RestaurantService restaurantService;
    private final ImageUploadService imageUploads;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RestaurantResponse create(@AuthenticationPrincipal CurrentUser user,
                                     @Valid @RequestBody RestaurantRequest request) {
        return restaurantService.create(user.id(), request);
    }

    @GetMapping
    public List<RestaurantResponse> list(@AuthenticationPrincipal CurrentUser user) {
        return restaurantService.listFor(user.id());
    }

    @GetMapping("/{restaurantId}")
    @PreAuthorize(MEMBER)
    public RestaurantResponse get(@PathVariable Long restaurantId) {
        return restaurantService.get(restaurantId);
    }

    @PutMapping("/{restaurantId}")
    @PreAuthorize(OWNER)
    public RestaurantResponse update(@PathVariable Long restaurantId,
                                     @Valid @RequestBody RestaurantRequest request) {
        return restaurantService.update(restaurantId, request);
    }

    @PutMapping(path = "/{restaurantId}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(OWNER)
    public RestaurantResponse uploadLogo(@PathVariable Long restaurantId, @RequestPart MultipartFile file) {
        imageUploads.replace(file, name -> restaurantService.replaceLogo(restaurantId, name));
        return restaurantService.get(restaurantId);
    }

    @PutMapping(path = "/{restaurantId}/cover", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(OWNER)
    public RestaurantResponse uploadCover(@PathVariable Long restaurantId, @RequestPart MultipartFile file) {
        imageUploads.replace(file, name -> restaurantService.replaceCover(restaurantId, name));
        return restaurantService.get(restaurantId);
    }

    @GetMapping("/{restaurantId}/settings")
    @PreAuthorize(MEMBER)
    public SettingsDto getSettings(@PathVariable Long restaurantId) {
        return restaurantService.getSettings(restaurantId);
    }

    @PutMapping("/{restaurantId}/settings")
    @PreAuthorize(OWNER)
    public SettingsDto updateSettings(@PathVariable Long restaurantId, @Valid @RequestBody SettingsDto request) {
        return restaurantService.updateSettings(restaurantId, request);
    }

    @GetMapping("/{restaurantId}/working-hours")
    @PreAuthorize(MEMBER)
    public WorkingHoursDto getWorkingHours(@PathVariable Long restaurantId) {
        return restaurantService.getWorkingHours(restaurantId);
    }

    @PutMapping("/{restaurantId}/working-hours")
    @PreAuthorize(OWNER)
    public WorkingHoursDto replaceWorkingHours(@PathVariable Long restaurantId,
                                               @Valid @RequestBody WorkingHoursDto request) {
        return restaurantService.replaceWorkingHours(restaurantId, request);
    }
}
