package com.restaurantqr.menu.service;

import com.restaurantqr.common.Texts;
import com.restaurantqr.common.exception.ConflictException;
import com.restaurantqr.common.exception.ResourceNotFoundException;
import com.restaurantqr.menu.dto.CategoryRequest;
import com.restaurantqr.menu.dto.CategoryResponse;
import com.restaurantqr.menu.entity.Category;
import com.restaurantqr.menu.repository.CategoryRepository;
import com.restaurantqr.menu.repository.MenuItemRepository;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private static final Long NO_CATEGORY = -1L;

    private final CategoryRepository categories;
    private final MenuItemRepository items;

    @Transactional(readOnly = true)
    public List<CategoryResponse> list(Long restaurantId) {
        return categories.findOverview(restaurantId);
    }

    @Transactional
    public CategoryResponse create(Long restaurantId, CategoryRequest request) {
        requireFreeName(restaurantId, request.name(), NO_CATEGORY);
        Category category = new Category(restaurantId);
        apply(request, category);
        return respond(categories.save(category));
    }

    @Transactional
    public CategoryResponse update(Long restaurantId, Long id, CategoryRequest request) {
        Category category = find(restaurantId, id);
        requireFreeName(restaurantId, request.name(), id);
        apply(request, category);
        return respond(category);
    }

    @Transactional
    public void delete(Long restaurantId, Long id) {
        Category category = find(restaurantId, id);
        if (items.existsByCategoryIdAndDeletedAtIsNull(id)) {
            throw new ConflictException("CATEGORY_NOT_EMPTY", "Move or delete the items in this category first");
        }
        category.setDeletedAt(Instant.now());
    }

    private Category find(Long restaurantId, Long id) {
        return categories.findForUpdate(id, restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Category"));
    }

    private void requireFreeName(Long restaurantId, String name, Long exceptId) {
        if (categories.nameTaken(restaurantId, name.strip(), exceptId)) {
            throw new ConflictException("DUPLICATE_CATEGORY", "You already have a category with this name");
        }
    }

    private static void apply(CategoryRequest request, Category category) {
        category.setName(request.name().strip());
        category.setDescription(Texts.blankToNull(request.description()));
        category.setDisplayOrder(request.displayOrder());
        category.setActive(request.active());
    }

    private CategoryResponse respond(Category c) {
        return new CategoryResponse(c.getId(), c.getName(), c.getDescription(), c.getDisplayOrder(), c.isActive(),
                items.countByCategoryIdAndDeletedAtIsNull(c.getId()));
    }
}
