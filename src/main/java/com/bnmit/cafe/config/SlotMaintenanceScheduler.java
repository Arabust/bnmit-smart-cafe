package com.bnmit.cafe.config;

import com.bnmit.cafe.service.CafeClockService;
import com.bnmit.cafe.service.SlotService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SlotMaintenanceScheduler {

    private final SlotService slotService;
    private final CafeClockService clockService;

    public SlotMaintenanceScheduler(SlotService slotService, CafeClockService clockService) {
        this.slotService = slotService;
        this.clockService = clockService;
    }

    // Automatically ensure the next 3 days always have pickup slots generated (daily at 00:05 IST)
    @Scheduled(cron = "0 5 0 * * *", zone = "Asia/Kolkata")
    public void ensureUpcomingSlots() {
        slotService.generateSlotsForRange(clockService.today(), 3);
    }
}
