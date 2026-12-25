package com.bnmit.cafe.service;

import com.bnmit.cafe.dto.ApiDtos.SlotRequest;
import com.bnmit.cafe.dto.ApiDtos.TimeSlotDto;
import com.bnmit.cafe.exception.BusinessRuleException;
import com.bnmit.cafe.exception.ResourceNotFoundException;
import com.bnmit.cafe.model.CafeMenu;
import com.bnmit.cafe.model.TimeSlot;
import com.bnmit.cafe.repository.CafeMenuRepository;
import com.bnmit.cafe.repository.TimeSlotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class SlotService {

    private final TimeSlotRepository slotRepository;
    private final CafeMenuRepository menuRepository;
    private final CafeSettingsService settingsService;
    private final CafeClockService clockService;

    public SlotService(TimeSlotRepository slotRepository,
                       CafeMenuRepository menuRepository,
                       CafeSettingsService settingsService,
                       CafeClockService clockService) {
        this.slotRepository = slotRepository;
        this.menuRepository = menuRepository;
        this.settingsService = settingsService;
        this.clockService = clockService;
    }

    @Transactional(readOnly = true)
    public List<TimeSlotDto> getSlotsForDate(LocalDate date, String menuCodeFilter) {
        LocalDate targetDate = date == null ? clockService.today() : date;
        LocalDateTime now = clockService.now();
        List<TimeSlot> slots = slotRepository.findByServiceDateOrderByStartTimeAsc(targetDate);
        return slots.stream()
                .filter(s -> menuCodeFilter == null || menuCodeFilter.isBlank() || "ANY".equalsIgnoreCase(menuCodeFilter)
                        || s.getMenu().getMenuCode().equalsIgnoreCase(menuCodeFilter))
                .map(s -> toDto(s, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TimeSlotDto> getAllUpcomingSlots(int daysAhead) {
        LocalDate start = clockService.today();
        LocalDate end = start.plusDays(Math.max(1, daysAhead));
        LocalDateTime now = clockService.now();
        return slotRepository.findByServiceDateBetweenOrderByServiceDateAscStartTimeAsc(start, end)
                .stream()
                .map(s -> toDto(s, now))
                .toList();
    }

    @Transactional
    public TimeSlotDto createSlot(SlotRequest req) {
        CafeMenu menu = menuRepository.findById(req.getMenuId())
                .orElseThrow(() -> new ResourceNotFoundException("Menu not found"));
        if (!req.getEndTime().isAfter(req.getStartTime())) {
            throw new BusinessRuleException("Slot end time must be after start time.");
        }
        if (slotRepository.existsByMenuMenuIdAndServiceDateAndStartTime(menu.getMenuId(), req.getServiceDate(), req.getStartTime())) {
            throw new BusinessRuleException("A slot already exists for that menu, date, and start time.");
        }
        int deadlineMin = settingsService.getInt(CafeSettingsService.KEY_ORDER_DEADLINE_MINUTES, 10);
        LocalDateTime deadline = req.getOrderDeadline() != null
                ? req.getOrderDeadline()
                : LocalDateTime.of(req.getServiceDate(), req.getStartTime()).minusMinutes(deadlineMin);

        TimeSlot slot = new TimeSlot(menu, req.getServiceDate(), req.getStartTime(), req.getEndTime(), req.getCapacity(), deadline);
        slot.setActive(req.isActive());
        return toDto(slotRepository.save(slot), clockService.now());
    }

    @Transactional
    public TimeSlotDto updateSlot(Long slotId, int capacity, boolean active, LocalDateTime orderDeadline) {
        TimeSlot slot = slotRepository.findByIdForUpdate(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Pickup slot not found"));
        if (capacity < slot.getReservedCount()) {
            throw new BusinessRuleException("Capacity cannot be less than already reserved orders (" + slot.getReservedCount() + ").");
        }
        slot.setCapacity(capacity);
        slot.setActive(active);
        if (orderDeadline != null) {
            slot.setOrderDeadline(orderDeadline);
        }
        return toDto(slotRepository.save(slot), clockService.now());
    }

    @Transactional
    public int generateDefaultSlotsForDate(LocalDate date) {
        int created = 0;
        int deadlineMin = settingsService.getInt(CafeSettingsService.KEY_ORDER_DEADLINE_MINUTES, 10);

        List<CafeMenu> menus = menuRepository.findAllByOrderByDisplayOrderAscMenuNameAsc();
        for (CafeMenu menu : menus) {
            if (!menu.isEnabled()) {
                continue;
            }
            if (!menu.isActiveOnDay(date.getDayOfWeek())) {
                continue;
            }
            List<LocalTime[]> windows = switch (menu.getMenuCode().toUpperCase()) {
                case "MORNING" -> List.of(
                        new LocalTime[]{LocalTime.of(8, 0), LocalTime.of(8, 30)},
                        new LocalTime[]{LocalTime.of(8, 30), LocalTime.of(9, 0)},
                        new LocalTime[]{LocalTime.of(9, 0), LocalTime.of(9, 30)},
                        new LocalTime[]{LocalTime.of(9, 30), LocalTime.of(10, 0)},
                        new LocalTime[]{LocalTime.of(10, 0), LocalTime.of(10, 30)},
                        new LocalTime[]{LocalTime.of(10, 30), LocalTime.of(11, 30)}
                );
                case "LUNCH" -> List.of(
                        new LocalTime[]{LocalTime.of(12, 0), LocalTime.of(12, 30)},
                        new LocalTime[]{LocalTime.of(12, 30), LocalTime.of(13, 0)},
                        new LocalTime[]{LocalTime.of(13, 0), LocalTime.of(13, 30)},
                        new LocalTime[]{LocalTime.of(13, 30), LocalTime.of(14, 0)},
                        new LocalTime[]{LocalTime.of(14, 0), LocalTime.of(14, 30)},
                        new LocalTime[]{LocalTime.of(14, 30), LocalTime.of(15, 0)}
                );
                case "SNACKS" -> List.of(
                        new LocalTime[]{LocalTime.of(15, 0), LocalTime.of(15, 30)},
                        new LocalTime[]{LocalTime.of(15, 30), LocalTime.of(16, 0)},
                        new LocalTime[]{LocalTime.of(16, 0), LocalTime.of(16, 30)},
                        new LocalTime[]{LocalTime.of(16, 30), LocalTime.of(17, 0)},
                        new LocalTime[]{LocalTime.of(17, 0), LocalTime.of(18, 0)}
                );
                default -> buildHourlyWindows(menu.getStartTime(), menu.getEndTime());
            };

            for (LocalTime[] w : windows) {
                if (!slotRepository.existsByMenuMenuIdAndServiceDateAndStartTime(menu.getMenuId(), date, w[0])) {
                    int defaultCap = switch (menu.getMenuCode().toUpperCase()) {
                        case "LUNCH" -> w[0].equals(LocalTime.of(13, 0)) ? 30 : (w[0].equals(LocalTime.of(13, 30)) ? 25 : 20);
                        case "MORNING" -> 20;
                        default -> 25;
                    };
                    LocalDateTime deadline = LocalDateTime.of(date, w[0]).minusMinutes(deadlineMin);
                    slotRepository.save(new TimeSlot(menu, date, w[0], w[1], defaultCap, deadline));
                    created++;
                }
            }
        }
        return created;
    }

    @Transactional
    public int generateSlotsForRange(LocalDate startDate, int days) {
        int total = 0;
        for (int i = 0; i < days; i++) {
            total += generateDefaultSlotsForDate(startDate.plusDays(i));
        }
        return total;
    }

    private List<LocalTime[]> buildHourlyWindows(LocalTime start, LocalTime end) {
        List<LocalTime[]> out = new ArrayList<>();
        LocalTime cursor = start;
        while (cursor.isBefore(end)) {
            LocalTime next = cursor.plusMinutes(30);
            if (next.isAfter(end)) {
                next = end;
            }
            out.add(new LocalTime[]{cursor, next});
            cursor = next;
        }
        return out;
    }

    public TimeSlotDto toDto(TimeSlot s, LocalDateTime now) {
        boolean deadlinePassed = now.isAfter(s.getOrderDeadline());
        boolean full = s.isFull();
        boolean eligible = s.isActive() && !deadlinePassed && !full;
        LocalDateTime slotStart = LocalDateTime.of(s.getServiceDate(), s.getStartTime());
        LocalDateTime slotEnd = LocalDateTime.of(s.getServiceDate(), s.getEndTime());
        boolean isImmediateWindow = !now.isBefore(slotStart.minusMinutes(15)) && now.isBefore(slotEnd);

        String statusLabel;
        if (!s.isActive()) {
            statusLabel = "Disabled";
        } else if (deadlinePassed) {
            statusLabel = "Closed";
        } else if (full) {
            statusLabel = "Full";
        } else if (s.getRemainingCapacity() <= 5) {
            statusLabel = "Filling Fast";
        } else {
            statusLabel = "Available";
        }

        return new TimeSlotDto(
                s.getSlotId(),
                s.getMenu().getMenuId(),
                s.getMenu().getMenuCode(),
                s.getMenu().getMenuName(),
                s.getServiceDate(),
                s.getServiceDate().format(CafeClockService.DATE_FMT),
                s.getStartTime().toString(),
                s.getEndTime().toString(),
                s.getStartTime().format(CafeClockService.TIME_FMT) + " - " + s.getEndTime().format(CafeClockService.TIME_FMT),
                s.getCapacity(),
                s.getReservedCount(),
                s.getRemainingCapacity(),
                s.getTokenPrefix(),
                s.getOrderDeadline().format(CafeClockService.DATE_TIME_FMT),
                deadlinePassed,
                full,
                s.isActive(),
                eligible,
                isImmediateWindow,
                statusLabel
        );
    }
}
