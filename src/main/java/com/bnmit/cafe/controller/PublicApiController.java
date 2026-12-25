package com.bnmit.cafe.controller;

import com.bnmit.cafe.dto.ApiDtos.MenusOverviewResponse;
import com.bnmit.cafe.service.CafeClockService;
import com.bnmit.cafe.service.CafeSettingsService;
import com.bnmit.cafe.service.MenuService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class PublicApiController {

    private final MenuService menuService;
    private final CafeClockService clockService;
    private final CafeSettingsService settingsService;

    public PublicApiController(MenuService menuService,
                               CafeClockService clockService,
                               CafeSettingsService settingsService) {
        this.menuService = menuService;
        this.clockService = clockService;
        this.settingsService = settingsService;
    }

    @GetMapping("/menus")
    public MenusOverviewResponse getMenus() {
        return menuService.getMenusOverview(false);
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "UP",
                "service", "BNMIT Smart Cafe",
                "timezone", clockService.getZoneId().getId(),
                "serverTimeIst", clockService.now().format(CafeClockService.DATE_TIME_FMT),
                "announcement", settingsService.get(CafeSettingsService.KEY_ANNOUNCEMENT, "")
        );
    }
}
