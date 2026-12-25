package com.bnmit.cafe.service;

import com.bnmit.cafe.model.CafeSetting;
import com.bnmit.cafe.repository.CafeSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CafeSettingsService {

    public static final String KEY_OPENING_TIME = "opening_time";
    public static final String KEY_CLOSING_TIME = "closing_time";
    public static final String KEY_ORDER_DEADLINE_MINUTES = "order_deadline_minutes_before_slot";
    public static final String KEY_CANCEL_CUTOFF_MINUTES = "cancel_cutoff_minutes_before_slot";
    public static final String KEY_PRE_ORDER_DAYS_AHEAD = "pre_order_days_ahead";
    public static final String KEY_CAFE_PHONE = "cafe_phone";
    public static final String KEY_CAFE_LOCATION = "cafe_location";
    public static final String KEY_ANNOUNCEMENT = "cafe_announcement";

    private final CafeSettingRepository repository;

    public CafeSettingsService(CafeSettingRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public String get(String key, String fallback) {
        return repository.findById(key).map(CafeSetting::getSettingValue).orElse(fallback);
    }

    @Transactional(readOnly = true)
    public int getInt(String key, int fallback) {
        try {
            return Integer.parseInt(get(key, String.valueOf(fallback)).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @Transactional(readOnly = true)
    public LocalTime getTime(String key, LocalTime fallback) {
        try {
            return LocalTime.parse(get(key, fallback.toString()).trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    @Transactional(readOnly = true)
    public Map<String, String> getAllAsMap() {
        List<CafeSetting> all = repository.findAll();
        Map<String, String> map = new LinkedHashMap<>();
        for (CafeSetting s : all) {
            map.put(s.getSettingKey(), s.getSettingValue());
        }
        return map;
    }

    @Transactional(readOnly = true)
    public List<CafeSetting> getAll() {
        return repository.findAll();
    }

    @Transactional
    public void ensureDefault(String key, String value, String description) {
        if (!repository.existsById(key)) {
            repository.save(new CafeSetting(key, value, description));
        }
    }

    @Transactional
    public Map<String, String> updateSettings(Map<String, String> updates) {
        for (Map.Entry<String, String> entry : updates.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue() == null ? "" : entry.getValue().trim();
            if (key.isBlank()) {
                continue;
            }
            CafeSetting setting = repository.findById(key)
                    .orElse(new CafeSetting(key, val, "Custom setting"));
            setting.setSettingValue(val);
            repository.save(setting);
        }
        return getAllAsMap();
    }
}
