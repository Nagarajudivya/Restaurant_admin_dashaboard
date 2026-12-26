package com.restaurantqr.menu.controller;

import com.restaurantqr.common.PageResponse;
import com.restaurantqr.common.storage.ImageUploadService;
import com.restaurantqr.menu.dto.AvailabilityRequest;
import com.restaurantqr.menu.dto.MenuItemRequest;
import com.restaurantqr.menu.dto.MenuItemResponse;
import com.restaurantqr.menu.service.MenuItemService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Owners only, except where a method has its own rule. */
@RestController
@RequestMapping("/api/v1/restaurants/{restaurantId}/menu-items")
@PreAuthorize("@restaurantAccess.isOwner(#restaurantId)")
@RequiredArgsConstructor
public class MenuItemController {

    private static final String MEMBER = "@restaurantAccess.isMember(#restaurantId)";

    private final MenuItemService menuItemService;
    private final ImageUploadService imageUploads;

    @GetMapping
    @PreAuthorize(MEMBER)
    public PageResponse<MenuItemResponse> search(
            @PathVariable Long restaurantId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return menuItemService.search(restaurantId, categoryId, search, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize(MEMBER)
    public MenuItemResponse get(@PathVariable Long restaurantId, @PathVariable Long id) {
        return menuItemService.get(restaurantId, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MenuItemResponse create(@PathVariable Long restaurantId, @Valid @RequestBody MenuItemRequest request) {
        return menuItemService.create(restaurantId, request);
    }

    @PutMapping("/{id}")
    public MenuItemResponse update(@PathVariable Long restaurantId, @PathVariable Long id,
                                   @Valid @RequestBody MenuItemRequest request) {
        return menuItemService.update(restaurantId, id, request);
    }

    @PatchMapping("/{id}/availability")
    public MenuItemResponse setAvailable(@PathVariable Long restaurantId, @PathVariable Long id,
                                         @Valid @RequestBody AvailabilityRequest request) {
        return menuItemService.setAvailable(restaurantId, id, request.available());
    }

    @PutMapping(path = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MenuItemResponse uploadImage(@PathVariable Long restaurantId, @PathVariable Long id,
                                        @RequestPart MultipartFile file) {
        imageUploads.replace(file, name -> menuItemService.replaceImage(restaurantId, id, name));
        return menuItemService.get(restaurantId, id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long restaurantId, @PathVariable Long id) {
        imageUploads.delete(menuItemService.delete(restaurantId, id));
    }
}
