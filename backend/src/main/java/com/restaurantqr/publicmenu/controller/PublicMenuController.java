package com.restaurantqr.publicmenu.controller;

import com.restaurantqr.publicmenu.dto.PublicContext;
import com.restaurantqr.publicmenu.dto.PublicMenu;
import com.restaurantqr.publicmenu.service.PublicMenuService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Open to everyone: SecurityConfig permits /api/v1/public/** without a login. */
@RestController
@RequestMapping("/api/v1/public")
@RequiredArgsConstructor
public class PublicMenuController {

    private final PublicMenuService publicMenuService;

    @GetMapping("/qr/{token}")
    public PublicContext resolve(@PathVariable String token) {
        return publicMenuService.resolve(token);
    }

    @GetMapping("/qr/{token}/menu")
    public PublicMenu menu(@PathVariable String token) {
        return publicMenuService.menu(token);
    }
}
