package com.health.monitor.service;

import com.health.monitor.dto.HealthRecordDTO;
import com.health.monitor.entity.HealthRecord;
import com.health.monitor.entity.HealthReport;
import com.health.monitor.vo.WeeklyChartVO;

import java.util.List;

public interface HealthService {
    HealthRecord saveRecord(Long userId, HealthRecordDTO dto);
    HealthReport generateReport(Long userId);
    HealthReport getLatestReport(Long userId);
    WeeklyChartVO getWeeklyChart(Long userId);
    List<HealthRecord> getRecentRecords(Long userId, int limit);
}