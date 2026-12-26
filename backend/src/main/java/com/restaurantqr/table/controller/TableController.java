package com.restaurantqr.table.controller;

import com.restaurantqr.table.dto.TableRequest;
import com.restaurantqr.table.dto.TableResponse;
import com.restaurantqr.table.service.TableService;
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
@RequestMapping("/api/v1/restaurants/{restaurantId}/tables")
@PreAuthorize("@restaurantAccess.isOwner(#restaurantId)")
@RequiredArgsConstructor
public class TableController {

    private final TableService tableService;

    @GetMapping
    @PreAuthorize("@restaurantAccess.isMember(#restaurantId)")
    public List<TableResponse> list(@PathVariable Long restaurantId) {
        return tableService.list(restaurantId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TableResponse create(@PathVariable Long restaurantId, @Valid @RequestBody TableRequest request) {
        return tableService.create(restaurantId, request);
    }

    @PutMapping("/{id}")
    public TableResponse update(@PathVariable Long restaurantId, @PathVariable Long id,
                                @Valid @RequestBody TableRequest request) {
        return tableService.update(restaurantId, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long restaurantId, @PathVariable Long id) {
        tableService.delete(restaurantId, id);
    }
}
