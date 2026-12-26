package com.restaurantqr.demo;

import com.restaurantqr.common.storage.StorageService;
import com.restaurantqr.menu.dto.CategoryRequest;
import com.restaurantqr.menu.dto.MenuItemRequest;
import com.restaurantqr.menu.entity.FoodType;
import com.restaurantqr.menu.entity.MenuItem;
import com.restaurantqr.menu.repository.MenuItemRepository;
import com.restaurantqr.menu.service.CategoryService;
import com.restaurantqr.menu.service.MenuItemService;
import com.restaurantqr.qr.dto.GenerateQrRequest;
import com.restaurantqr.qr.service.QrCodeService;
import com.restaurantqr.restaurant.dto.RestaurantRequest;
import com.restaurantqr.restaurant.dto.SettingsDto;
import com.restaurantqr.restaurant.dto.WorkingHoursDto;
import com.restaurantqr.restaurant.dto.WorkingHoursDto.Period;
import com.restaurantqr.restaurant.service.RestaurantService;
import com.restaurantqr.staff.dto.CreateStaffRequest;
import com.restaurantqr.staff.service.StaffService;
import com.restaurantqr.table.dto.TableRequest;
import com.restaurantqr.table.service.TableService;
import com.restaurantqr.user.entity.User;
import com.restaurantqr.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Example restaurants for trying the app. Exists only while the "demo" profile is on. Everything
 * belongs to accounts ending in @demo.example, so it can be removed without touching other data.
 */
@Slf4j
@Component
@Profile("demo")
@RequiredArgsConstructor
class DemoData implements ApplicationRunner {

    static final String OWNER = "owner@demo.example";
    static final String STAFF = "staff@demo.example";
    static final String NEW_STAFF = "newstaff@demo.example";
    static final String OTHER_OWNER = "cafe@demo.example";
    private static final BigDecimal TAX = new BigDecimal("5.00");
    private static final String ZONE = "Asia/Kolkata";

    private final RestaurantService restaurants;
    private final StaffService staff;
    private final CategoryService categories;
    private final MenuItemService menuItems;
    private final MenuItemRepository menuItemRepository;
    private final TableService tables;
    private final QrCodeService qrCodes;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final StorageService storage;
    private final DemoOrders orders;
    private final JdbcClient jdbc;
    private final Clock clock;

    @Value("${app.demo.password}")
    private String password;
    @Value("${app.demo.remove}")
    private boolean remove;

    private record Dish(String category, String name, String description, int price, FoodType type) {
    }

    private static final List<Dish> SPICE_GARDEN = List.of(
            new Dish("Starters", "Chicken 65", "Crisp fried chicken with curry leaves and chilli.", 280, FoodType.NON_VEG),
            new Dish("Starters", "Paneer Tikka", "Cottage cheese grilled in a clay oven, with mint chutney.", 240, FoodType.VEG),
            new Dish("Main course", "Butter Chicken", "Chicken in a mild tomato and butter sauce.", 340, FoodType.NON_VEG),
            new Dish("Main course", "Dal Makhani", "Black lentils cooked slowly overnight.", 220, FoodType.VEG),
            new Dish("Starters", "Veg Spring Rolls", "Six crisp rolls with sweet chilli sauce.", 180, FoodType.VEG),
            new Dish("Main course", "Kadai Paneer", "Cottage cheese with peppers and ground spices.", 260, FoodType.VEG),
            new Dish("Main course", "Egg Curry", "Two eggs in an onion and tomato gravy.", 210, FoodType.EGG),
            new Dish("Rice and breads", "Veg Biryani", "Basmati rice layered with vegetables and saffron.", 230, FoodType.VEG),
            new Dish("Rice and breads", "Chicken Biryani", "Served with raita and a boiled egg.", 300, FoodType.NON_VEG),
            new Dish("Rice and breads", "Garlic Naan", "Bread from the clay oven with garlic and butter.", 70, FoodType.VEG),
            new Dish("Desserts", "Gulab Jamun", "Two warm milk dumplings in rose syrup.", 90, FoodType.VEG),
            new Dish("Drinks", "Sweet Lassi", "Chilled yoghurt drink.", 80, FoodType.VEG),
            new Dish("Drinks", "Masala Chai", "Tea with ginger and cardamom.", 40, FoodType.VEG));
    private static final List<Dish> BLUE_LOTUS = List.of(
            new Dish("Coffee", "Cappuccino", "Espresso with foamed milk.", 160, FoodType.VEG),
            new Dish("Coffee", "Cold Coffee", "Blended with vanilla ice cream.", 190, FoodType.VEG),
            new Dish("Snacks", "Veg Sandwich", "Grilled, with cheese and vegetables.", 150, FoodType.VEG),
            new Dish("Snacks", "Chocolate Brownie", "Served warm. Contains egg.", 140, FoodType.EGG));

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (remove) {
            removeAll();
            return;
        }
        if (users.existsByEmail(OWNER)) {
            refreshPhotos();
            log.info("Demo data is already there. Its photos were renewed. To start again, remove it first with DEMO_REMOVE=true");
            return;
        }
        if (password.length() < 10) {
            throw new IllegalStateException("Set DEMO_PASSWORD to at least 10 characters");
        }
        String menu = createSpiceGarden();
        createBlueLotus();
        log.info("""
                Demo data is ready. All accounts use your DEMO_PASSWORD.
                  Owner:            {}
                  Staff:            {}
                  New staff member: {} (must choose a password first)
                  Another owner:    {}
                  Customer menu:    {}""", OWNER, STAFF, NEW_STAFF, OTHER_OWNER, menu);
    }

    private String createSpiceGarden() {
        Long id = createRestaurant(OWNER, "Asha Rao", "Spice Garden (demo)",
                "North and South Indian food, cooked fresh for every order.", "Bengaluru");
        addRestaurantPhotos(id);
        List<MenuItem> dishes = createMenu(id, SPICE_GARDEN);

        staff.create(id, new CreateStaffRequest("Ravi Kumar", STAFF, password));
        User waiter = users.findByEmail(STAFF).orElseThrow();
        waiter.setMustChangePassword(false);
        staff.create(id, new CreateStaffRequest("Neha Singh", NEW_STAFF, password)); // shows the first login

        List<Long> tableIds = createTables(id, "T1", "T2", "T3", "T4", "T5", "Patio 1");
        String menu = qrCodes.generate(id, new GenerateQrRequest(new HashSet<>(tableIds), null)).stream()
                .filter(code -> code.tableNumber().equals("T1")).findFirst().orElseThrow().url();

        var shop = new DemoOrders.Shop(id, ZoneId.of(ZONE), TAX, tableIds, dishes, waiter.getId());
        orders.addPastMonth(shop, clock.instant());
        orders.addOpenOrders(shop, clock.instant());
        // After the orders, because it was still available then.
        MenuItem soldOut = dishes.stream().filter(d -> d.getName().equals("Kadai Paneer")).findFirst().orElseThrow();
        menuItems.setAvailable(id, soldOut.getId(), false);
        return menu;
    }

    /** A second, separate restaurant. Its owner sees nothing of the first one. */
    private void createBlueLotus() {
        Long id = createRestaurant(OTHER_OWNER, "Kabir Shah", "Blue Lotus Cafe (demo)", "Coffee and snacks.", "Pune");
        createMenu(id, BLUE_LOTUS);
        qrCodes.generate(id, new GenerateQrRequest(new HashSet<>(createTables(id, "1", "2", "3")), null));
    }

    private Long createRestaurant(String email, String ownerName, String name, String description, String city) {
        User owner = users.save(new User(ownerName, email, passwordEncoder.encode(password)));
        Long id = restaurants.createForOwner(owner, name).getId();
        restaurants.update(id, new RestaurantRequest(name, description, "+91 90000 00000", email,
                "1 Example Street", city, null, null));
        restaurants.updateSettings(id, new SettingsDto("INR", ZONE, TAX, true));
        // Always open, so that ordering can be tried at any time.
        restaurants.replaceWorkingHours(id, new WorkingHoursDto(IntStream.rangeClosed(1, 7).boxed()
                .flatMap(day -> Stream.of(new Period(day, LocalTime.MIDNIGHT, LocalTime.NOON),
                        new Period(day, LocalTime.NOON, LocalTime.MIDNIGHT)))
                .toList()));
        return id;
    }

    private List<MenuItem> createMenu(Long restaurantId, List<Dish> menu) {
        List<String> names = menu.stream().map(Dish::category).distinct().toList();
        List<Long> categoryIds = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            categoryIds.add(categories.create(restaurantId, new CategoryRequest(names.get(i), null, i + 1, true)).id());
        }
        List<MenuItem> created = new ArrayList<>();
        for (int i = 0; i < menu.size(); i++) {
            Dish dish = menu.get(i);
            Long id = menuItems.create(restaurantId, new MenuItemRequest(
                    categoryIds.get(names.indexOf(dish.category())), dish.name(), dish.description(),
                    BigDecimal.valueOf(dish.price()), dish.type(), true, i + 1)).id();
            DemoPictures.of(dish.name()).ifPresent(
                    photo -> menuItems.replaceImage(restaurantId, id, storage.store(photo, "jpg")));
            created.add(menuItemRepository.findInRestaurant(id, restaurantId).orElseThrow());
        }
        return created;
    }

    private List<Long> createTables(Long restaurantId, String... numbers) {
        return Stream.of(numbers)
                .map(number -> tables.create(restaurantId, new TableRequest(number, 4, true)).id()).toList();
    }

    /** Demo data from an older version gets the current photos. Orders and other changes stay. */
    private void refreshPhotos() {
        List<String> previous = new ArrayList<>();
        for (Long id : jdbc.sql(DEMO_RESTAURANTS).query(Long.class).list()) {
            Map<Long, String> dishes = jdbc.sql("SELECT id, name FROM menu_items WHERE restaurant_id = :id AND deleted_at IS NULL")
                    .param("id", id).query().listOfRows().stream()
                    .collect(Collectors.toMap(row -> (Long) row.get("id"), row -> (String) row.get("name")));
            dishes.forEach((dishId, name) -> DemoPictures.of(name).ifPresent(photo ->
                    previous.add(menuItems.replaceImage(id, dishId, storage.store(photo, "jpg")))));
            if (dishes.containsValue("Dal Makhani")) { // Spice Garden
                previous.addAll(addRestaurantPhotos(id));
            }
        }
        previous.stream().filter(Objects::nonNull).forEach(storage::delete);
    }

    /** Returns the names of the photos they replace, or null for none. */
    private List<String> addRestaurantPhotos(Long id) {
        return Arrays.asList(
                restaurants.replaceCover(id, storage.store(DemoPictures.of("cover").orElseThrow(), "jpg")),
                restaurants.replaceLogo(id, storage.store(DemoPictures.of("veg biryani").orElseThrow(), "jpg")));
    }

    private void removeAll() {
        List<String> images = jdbc.sql("""
                SELECT image_path FROM menu_items WHERE image_path IS NOT NULL AND restaurant_id IN (%1$s)
                UNION ALL SELECT logo_path FROM restaurants WHERE logo_path IS NOT NULL AND id IN (%1$s)
                UNION ALL SELECT cover_path FROM restaurants WHERE cover_path IS NOT NULL AND id IN (%1$s)
                """.formatted(DEMO_RESTAURANTS)).query(String.class).list();
        jdbc.sql("DELETE FROM order_status_history WHERE order_id IN (SELECT id FROM orders WHERE restaurant_id IN ("
                + DEMO_RESTAURANTS + "))").update();
        // Rows that point to others go first.
        for (String table : List.of("order_items", "orders", "order_counters", "qr_codes", "restaurant_tables",
                "menu_items", "categories", "restaurant_working_hours", "restaurant_settings")) {
            jdbc.sql("DELETE FROM " + table + " WHERE restaurant_id IN (" + DEMO_RESTAURANTS + ")").update();
        }
        List<Long> ids = jdbc.sql(DEMO_RESTAURANTS).query(Long.class).list();
        for (Long id : ids) {
            jdbc.sql("DELETE FROM restaurant_users WHERE restaurant_id = :id").param("id", id).update();
            jdbc.sql("DELETE FROM restaurants WHERE id = :id").param("id", id).update();
        }
        jdbc.sql("DELETE FROM restaurant_users WHERE user_id IN (" + DEMO_USERS + ")").update();
        jdbc.sql("DELETE FROM refresh_tokens WHERE user_id IN (" + DEMO_USERS + ")").update();
        jdbc.sql("DELETE FROM users WHERE id IN (" + DEMO_USERS + ")").update();
        images.forEach(storage::delete);
        log.info("Removed {} demo restaurants and all demo accounts", ids.size());
    }

    private static final String DEMO_USERS = "SELECT id FROM users WHERE email LIKE '%@demo.example'";
    private static final String DEMO_RESTAURANTS = """
            SELECT ru.restaurant_id FROM restaurant_users ru
              JOIN roles ro ON ro.id = ru.role_id AND ro.code = 'OWNER'
              JOIN users u ON u.id = ru.user_id
             WHERE u.email LIKE '%@demo.example'
            """;
}
