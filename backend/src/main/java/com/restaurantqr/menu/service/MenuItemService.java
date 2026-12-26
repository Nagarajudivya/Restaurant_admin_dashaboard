package com.restaurantqr.menu.service;

import com.restaurantqr.common.PageResponse;
import com.restaurantqr.common.SearchPattern;
import com.restaurantqr.common.Texts;
import com.restaurantqr.common.exception.ResourceNotFoundException;
import com.restaurantqr.menu.dto.MenuItemRequest;
import com.restaurantqr.menu.dto.MenuItemResponse;
import com.restaurantqr.menu.entity.MenuItem;
import com.restaurantqr.menu.repository.CategoryRepository;
import com.restaurantqr.menu.repository.MenuItemRepository;
import java.math.RoundingMode;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MenuItemService {

    private final MenuItemRepository items;
    private final CategoryRepository categories;

    @Transactional(readOnly = true)
    public PageResponse<MenuItemResponse> search(Long restaurantId, Long categoryId, String search,
                                                 int page, int size) {
        Page<MenuItem> found = items.search(restaurantId, categoryId, SearchPattern.contains(search),
                PageRequest.of(page, size));
        return PageResponse.of(found.map(MenuItemResponse::from).getContent(), page, size, found.getTotalElements());
    }

    @Transactional(readOnly = true)
    public MenuItemResponse get(Long restaurantId, Long id) {
        return MenuItemResponse.from(find(restaurantId, id));
    }

    @Transactional
    public MenuItemResponse create(Long restaurantId, MenuItemRequest request) {
        MenuItem item = new MenuItem(restaurantId);
        apply(request, item);
        return MenuItemResponse.from(items.save(item));
    }

    @Transactional
    public MenuItemResponse update(Long restaurantId, Long id, MenuItemRequest request) {
        MenuItem item = find(restaurantId, id);
        apply(request, item);
        return MenuItemResponse.from(item);
    }

    @Transactional
    public MenuItemResponse setAvailable(Long restaurantId, Long id, boolean available) {
        MenuItem item = find(restaurantId, id);
        item.setAvailable(available);
        return MenuItemResponse.from(item);
    }

    /** Returns the previous image name, so that its file can be deleted. */
    @Transactional
    public String replaceImage(Long restaurantId, Long id, String fileName) {
        MenuItem item = find(restaurantId, id);
        String previous = item.getImagePath();
        item.setImagePath(fileName);
        return previous;
    }

    /** Returns the image name, so that its file can be deleted. */
    @Transactional
    public String delete(Long restaurantId, Long id) {
        MenuItem item = find(restaurantId, id);
        item.setDeletedAt(Instant.now());
        String image = item.getImagePath();
        item.setImagePath(null);
        return image;
    }

    private MenuItem find(Long restaurantId, Long id) {
        return items.findInRestaurant(id, restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Menu item"));
    }

    private void apply(MenuItemRequest request, MenuItem item) {
        // Looked up inside this restaurant, so another restaurant's category ID is simply not found.
        item.setCategory(categories.findForUpdate(request.categoryId(), item.getRestaurantId())
                .orElseThrow(() -> new ResourceNotFoundException("Category")));
        item.setName(request.name().strip());
        item.setDescription(Texts.blankToNull(request.description()));
        // Validation allows at most two decimals, so this only turns 240 into 240.00.
        item.setPrice(request.price().setScale(2, RoundingMode.UNNECESSARY));
        item.setFoodType(request.foodType());
        item.setAvailable(request.available());
        item.setDisplayOrder(request.displayOrder());
    }
}
