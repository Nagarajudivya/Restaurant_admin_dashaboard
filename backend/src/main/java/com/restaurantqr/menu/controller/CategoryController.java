package com.restaurantqr.menu.controller;

import com.restaurantqr.menu.dto.CategoryRequest;
import com.restaurantqr.menu.dto.CategoryResponse;
import com.restaurantqr.menu.service.CategoryService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Owners only, except where a method has its own rule. */
@RestController
@RequestMapping("/api/v1/restaurants/{restaurantId}/categories")
@PreAuthorize("@restaurantAccess.isOwner(#restaurantId)")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    @PreAuthorize("@restaurantAccess.isMember(#restaurantId)")
    public List<CategoryResponse> list(@PathVariable Long restaurantId) {
        return categoryService.list(restaurantId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse create(@PathVariable Long restaurantId, @Valid @RequestBody CategoryRequest request) {
        return categoryService.create(restaurantId, request);
    }

    @PutMapping("/{id}")
    public CategoryResponse update(@PathVariable Long restaurantId, @PathVariable Long id,
                                   @Valid @RequestBody CategoryRequest request) {
        return categoryService.update(restaurantId, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long restaurantId, @PathVariable Long id) {
        categoryService.delete(restaurantId, id);
    }
}
