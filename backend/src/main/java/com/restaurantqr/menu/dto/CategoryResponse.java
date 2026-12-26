package com.restaurantqr.menu.dto;

public record CategoryResponse(Long id, String name, String description, int displayOrder, boolean active,
                               long itemCount) {
}
