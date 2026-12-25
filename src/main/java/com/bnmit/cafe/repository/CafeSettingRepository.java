package com.bnmit.cafe.repository;

import com.bnmit.cafe.model.CafeSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CafeSettingRepository extends JpaRepository<CafeSetting, String> {
}
