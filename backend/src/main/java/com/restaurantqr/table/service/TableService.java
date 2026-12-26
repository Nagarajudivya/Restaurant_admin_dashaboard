package com.restaurantqr.table.service;

import com.restaurantqr.common.exception.ConflictException;
import com.restaurantqr.common.exception.ResourceNotFoundException;
import com.restaurantqr.qr.entity.QrCode;
import com.restaurantqr.qr.repository.QrCodeRepository;
import com.restaurantqr.table.dto.TableRequest;
import com.restaurantqr.table.dto.TableResponse;
import com.restaurantqr.table.entity.RestaurantTable;
import com.restaurantqr.table.repository.RestaurantTableRepository;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TableService {

    private static final Long NO_TABLE = -1L;

    private final RestaurantTableRepository tables;
    private final QrCodeRepository qrCodes;

    @Transactional(readOnly = true)
    public List<TableResponse> list(Long restaurantId) {
        Map<Long, QrCode> codes = qrCodes.findCurrent(restaurantId).stream()
                .collect(Collectors.toMap(code -> code.getTable().getId(), Function.identity()));
        return tables.findByRestaurantIdOrderByTableNumberAsc(restaurantId).stream()
                .map(table -> TableResponse.from(table, codes.get(table.getId()))).toList();
    }

    @Transactional
    public TableResponse create(Long restaurantId, TableRequest request) {
        requireFreeNumber(restaurantId, request.tableNumber(), NO_TABLE);
        RestaurantTable table = new RestaurantTable(restaurantId);
        apply(request, table);
        return TableResponse.from(tables.save(table), null);
    }

    @Transactional
    public TableResponse update(Long restaurantId, Long id, TableRequest request) {
        RestaurantTable table = find(restaurantId, id);
        requireFreeNumber(restaurantId, request.tableNumber(), id);
        apply(request, table);
        return TableResponse.from(table, qrCodes.findCurrentOfTable(id).orElse(null));
    }

    /**
     * Orders point to their table, so PostgreSQL refuses to delete a table that has any. Letting the
     * database decide is safer than checking first: an order could arrive between check and delete.
     */
    @Transactional
    public void delete(Long restaurantId, Long id) {
        RestaurantTable table = find(restaurantId, id);
        // Undone together with everything else if the table turns out to be in use.
        qrCodes.deleteAllOfTable(id);
        tables.delete(table);
        try {
            tables.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("TABLE_IN_USE",
                    "This table has orders, so it cannot be deleted. Deactivate it instead.");
        }
    }

    private RestaurantTable find(Long restaurantId, Long id) {
        return tables.findByIdAndRestaurantId(id, restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Table"));
    }

    private void requireFreeNumber(Long restaurantId, String tableNumber, Long exceptId) {
        if (tables.numberTaken(restaurantId, tableNumber.strip(), exceptId)) {
            throw new ConflictException("DUPLICATE_TABLE", "You already have a table with this number");
        }
    }

    private static void apply(TableRequest request, RestaurantTable table) {
        table.setTableNumber(request.tableNumber().strip());
        table.setCapacity(request.capacity());
        table.setActive(request.active());
    }
}
