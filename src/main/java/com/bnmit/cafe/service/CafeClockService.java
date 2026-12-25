package com.bnmit.cafe.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.*;
import java.time.format.DateTimeFormatter;

@Component
public class CafeClockService {

    public static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");
    public static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");
    public static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final ZoneId zoneId;
    private volatile Clock clock;

    public CafeClockService(@Value("${cafe.timezone:Asia/Kolkata}") String timezone) {
        this.zoneId = ZoneId.of(timezone);
        this.clock = Clock.system(this.zoneId);
    }

    public ZoneId getZoneId() {
        return zoneId;
    }

    public LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public LocalTime currentTime() {
        return LocalTime.now(clock).withNano(0);
    }

    public DayOfWeek currentDay() {
        return today().getDayOfWeek();
    }

    public void setFixedClock(Clock fixedClock) {
        this.clock = fixedClock.withZone(zoneId);
    }

    public void resetClock() {
        this.clock = Clock.system(zoneId);
    }
}
