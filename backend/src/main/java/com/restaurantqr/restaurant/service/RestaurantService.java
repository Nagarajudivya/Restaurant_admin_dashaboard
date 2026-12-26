package com.restaurantqr.restaurant.service;

import com.restaurantqr.common.Texts;
import com.restaurantqr.common.exception.InvalidFieldException;
import com.restaurantqr.common.exception.ResourceNotFoundException;
import com.restaurantqr.restaurant.dto.RestaurantRequest;
import com.restaurantqr.restaurant.dto.RestaurantResponse;
import com.restaurantqr.restaurant.dto.SettingsDto;
import com.restaurantqr.restaurant.dto.WorkingHoursDto;
import com.restaurantqr.restaurant.entity.Restaurant;
import com.restaurantqr.restaurant.entity.RestaurantSettings;
import com.restaurantqr.restaurant.entity.RestaurantUser;
import com.restaurantqr.restaurant.entity.WorkingHours;
import com.restaurantqr.restaurant.repository.RestaurantRepository;
import com.restaurantqr.restaurant.repository.RestaurantSettingsRepository;
import com.restaurantqr.restaurant.repository.RestaurantUserRepository;
import com.restaurantqr.restaurant.repository.WorkingHoursRepository;
import com.restaurantqr.user.entity.RoleCode;
import com.restaurantqr.user.entity.User;
import com.restaurantqr.user.repository.RoleRepository;
import com.restaurantqr.user.repository.UserRepository;
import java.time.ZoneId;
import java.util.Currency;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Callers must have checked access to the restaurant; controllers do so with {@code @PreAuthorize}. */
@Service
@RequiredArgsConstructor
public class RestaurantService {

    private final RestaurantRepository restaurants;
    private final RestaurantSettingsRepository settings;
    private final RestaurantUserRepository memberships;
    private final WorkingHoursRepository workingHours;
    private final UserRepository users;
    private final RoleRepository roles;
    private final SlugGenerator slugs;

    /** Creates the restaurant, its default settings and the owner's membership together. */
    @Transactional
    public Restaurant createForOwner(User owner, String name) {
        Restaurant restaurant = restaurants.save(new Restaurant(name.strip(), slugs.generate(name)));
        settings.save(new RestaurantSettings(restaurant));
        memberships.save(new RestaurantUser(restaurant, owner, roles.getByCode(RoleCode.OWNER)));
        return restaurant;
    }

    @Transactional
    public RestaurantResponse create(Long ownerId, RestaurantRequest request) {
        Restaurant restaurant = createForOwner(users.getReferenceById(ownerId), request.name());
        apply(request, restaurant);
        return RestaurantResponse.from(restaurant);
    }

    @Transactional(readOnly = true)
    public List<RestaurantResponse> listFor(Long userId) {
        return memberships.findActiveMemberships(userId).stream()
                .map(membership -> RestaurantResponse.from(membership.getRestaurant()))
                .toList();
    }

    @Transactional(readOnly = true)
    public RestaurantResponse get(Long restaurantId) {
        return RestaurantResponse.from(find(restaurantId));
    }

    /** The slug stays the same when the name changes, so that existing links keep their address. */
    @Transactional
    public RestaurantResponse update(Long restaurantId, RestaurantRequest request) {
        Restaurant restaurant = find(restaurantId);
        apply(request, restaurant);
        return RestaurantResponse.from(restaurant);
    }

    @Transactional
    public String replaceLogo(Long restaurantId, String fileName) {
        Restaurant restaurant = find(restaurantId);
        String previous = restaurant.getLogoPath();
        restaurant.setLogoPath(fileName);
        return previous;
    }

    @Transactional
    public String replaceCover(Long restaurantId, String fileName) {
        Restaurant restaurant = find(restaurantId);
        String previous = restaurant.getCoverPath();
        restaurant.setCoverPath(fileName);
        return previous;
    }

    @Transactional(readOnly = true)
    public SettingsDto getSettings(Long restaurantId) {
        return SettingsDto.from(findSettings(restaurantId));
    }

    @Transactional
    public SettingsDto updateSettings(Long restaurantId, SettingsDto request) {
        if (Currency.getAvailableCurrencies().stream().noneMatch(c -> c.getCurrencyCode().equals(request.currency()))) {
            throw new InvalidFieldException("currency", "must be a currency code such as INR");
        }
        if (!ZoneId.getAvailableZoneIds().contains(request.timezone())) {
            throw new InvalidFieldException("timezone", "must be a timezone such as Asia/Kolkata");
        }
        RestaurantSettings current = findSettings(restaurantId);
        current.setCurrency(request.currency());
        current.setTimezone(request.timezone());
        current.setTaxPercent(request.taxPercent());
        current.setAcceptingOrders(request.acceptingOrders());
        return SettingsDto.from(current);
    }

    @Transactional(readOnly = true)
    public WorkingHoursDto getWorkingHours(Long restaurantId) {
        return WorkingHoursDto.from(workingHours.findByRestaurantIdOrderByDayOfWeekAscOpensAtAsc(restaurantId));
    }

    /** Replaces the whole week, which is simpler and safer than patching single periods. */
    @Transactional
    public WorkingHoursDto replaceWorkingHours(Long restaurantId, WorkingHoursDto request) {
        WorkingHoursRules.check(request.hours());
        restaurants.findForUpdate(restaurantId).orElseThrow(() -> new ResourceNotFoundException("Restaurant"));
        workingHours.deleteAllOf(restaurantId);
        workingHours.saveAllAndFlush(request.hours().stream()
                .map(p -> new WorkingHours(restaurantId, p.dayOfWeek(), p.opensAt(), p.closesAt()))
                .toList());
        return getWorkingHours(restaurantId);
    }

    private Restaurant find(Long restaurantId) {
        return restaurants.findById(restaurantId).orElseThrow(() -> new ResourceNotFoundException("Restaurant"));
    }

    private RestaurantSettings findSettings(Long restaurantId) {
        return settings.findById(restaurantId).orElseThrow(() -> new ResourceNotFoundException("Restaurant"));
    }

    private static void apply(RestaurantRequest request, Restaurant restaurant) {
        restaurant.setName(request.name().strip());
        restaurant.setDescription(Texts.blankToNull(request.description()));
        restaurant.setPhone(Texts.blankToNull(request.phone()));
        restaurant.setEmail(Texts.blankToNull(request.email()));
        restaurant.setAddressLine(Texts.blankToNull(request.addressLine()));
        restaurant.setCity(Texts.blankToNull(request.city()));
        restaurant.setState(Texts.blankToNull(request.state()));
        restaurant.setPostalCode(Texts.blankToNull(request.postalCode()));
    }
}
