package com.restaurantqr.publicmenu.service;

import com.restaurantqr.common.storage.FileUrl;
import com.restaurantqr.menu.entity.Category;
import com.restaurantqr.menu.entity.MenuItem;
import com.restaurantqr.menu.repository.MenuItemRepository;
import com.restaurantqr.publicmenu.dto.PublicContext;
import com.restaurantqr.publicmenu.dto.PublicContext.RestaurantInfo;
import com.restaurantqr.publicmenu.dto.PublicContext.TableInfo;
import com.restaurantqr.publicmenu.dto.PublicContext.UnavailableReason;
import com.restaurantqr.publicmenu.dto.PublicMenu;
import com.restaurantqr.qr.entity.QrCode;
import com.restaurantqr.restaurant.entity.Restaurant;
import com.restaurantqr.restaurant.entity.RestaurantSettings;
import com.restaurantqr.restaurant.repository.RestaurantSettingsRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Serves customers, who are not logged in. The token alone decides the restaurant and the table. */
@Service
@RequiredArgsConstructor
public class PublicMenuService {

    private final TableScanService scans;
    private final RestaurantSettingsRepository settings;
    private final MenuItemRepository menuItems;

    @Transactional(readOnly = true)
    public PublicContext resolve(String token) {
        QrCode code = scans.findUsable(token);
        RestaurantSettings config = settings.findById(code.getRestaurantId()).orElseThrow();
        Restaurant restaurant = config.getRestaurant();
        UnavailableReason reason = scans.unavailableReason(code, config);
        return new PublicContext(
                new RestaurantInfo(restaurant.getName(), restaurant.getSlug(), restaurant.getDescription(),
                        FileUrl.of(restaurant.getLogoPath()), FileUrl.of(restaurant.getCoverPath()),
                        config.getCurrency(), config.getTaxPercent()),
                new TableInfo(code.getTable().getTableNumber()), reason == null, reason);
    }

    /** The menu can be read even while ordering is off. */
    @Transactional(readOnly = true)
    public PublicMenu menu(String token) {
        QrCode code = scans.findUsable(token);
        // LinkedHashMap keeps the order chosen by the query.
        Map<Category, List<MenuItem>> byCategory = menuItems.findPublicMenu(code.getRestaurantId()).stream()
                .collect(Collectors.groupingBy(MenuItem::getCategory, LinkedHashMap::new, Collectors.toList()));
        return new PublicMenu(byCategory.entrySet().stream()
                .map(entry -> new PublicMenu.CategorySection(entry.getKey().getId(), entry.getKey().getName(),
                        entry.getValue().stream().map(PublicMenu.Item::from).toList()))
                .toList());
    }
}
