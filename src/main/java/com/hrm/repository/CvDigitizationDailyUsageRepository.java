package com.hrm.repository;

import com.hrm.entity.CvDigitizationDailyUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

public interface CvDigitizationDailyUsageRepository extends JpaRepository<CvDigitizationDailyUsage, LocalDate> {
    @Modifying
    @Transactional
    @Query(value = "INSERT INTO cv_digitization_daily_usage (usage_date, request_count) VALUES (:usageDate, 1) " +
            "ON CONFLICT (usage_date) DO UPDATE SET request_count = cv_digitization_daily_usage.request_count + 1 " +
            "WHERE cv_digitization_daily_usage.request_count < :dailyLimit", nativeQuery = true)
    int tryConsumeDailyRequest(@Param("usageDate") LocalDate usageDate, @Param("dailyLimit") int dailyLimit);
}
