package com.health.monitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.health.monitor.dto.HealthRecordDTO;
import com.health.monitor.entity.HealthRecord;
import com.health.monitor.entity.HealthReport;
import com.health.monitor.mapper.HealthRecordMapper;
import com.health.monitor.mapper.HealthReportMapper;
import com.health.monitor.service.AlertService;
import com.health.monitor.service.HealthService;
import com.health.monitor.utils.HealthEvaluator;
import com.health.monitor.vo.WeeklyChartVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class HealthServiceImpl implements HealthService {

    private final HealthRecordMapper healthRecordMapper;
    private final HealthReportMapper healthReportMapper;
    private final AlertService alertService;

    @Override
    public HealthRecord saveRecord(Long userId, HealthRecordDTO dto) {
        String status = HealthEvaluator.evaluateStatus(dto.getHeartRate(), dto.getSpo2());

        HealthRecord record = new HealthRecord();
        record.setUserId(userId);
        record.setHeartRate(dto.getHeartRate());
        record.setSpo2(dto.getSpo2());
        record.setTemperature(dto.getTemperature());
        record.setStatus(status);
        record.setRecordTime(LocalDateTime.now());
        healthRecordMapper.insert(record);

        // 触发预警
        if ("danger".equals(status)) {
            alertService.saveAlert(userId, "danger",
                    "HR:" + dto.getHeartRate() + " SpO2:" + dto.getSpo2(),
                    "检测到危险状态：心率 " + dto.getHeartRate() + " BPM，血氧 " + dto.getSpo2() + "%，请立即就医！");
        } else if ("warning".equals(status)) {
            alertService.saveAlert(userId, "warning",
                    "HR:" + dto.getHeartRate() + " SpO2:" + dto.getSpo2(),
                    "检测到异常：心率 " + dto.getHeartRate() + " BPM，血氧 " + dto.getSpo2() + "%，请注意休息。");
        }

        return record;
    }

    @Override
    public HealthReport generateReport(Long userId) {
        List<HealthRecord> records = healthRecordMapper.selectWeekRecords(userId);
        if (records.isEmpty()) {
            throw new RuntimeException("暂无本周健康数据，无法生成报告");
        }

        // 统计
        double avgHR   = records.stream().mapToInt(HealthRecord::getHeartRate).average().orElse(0);
        double avgSpo2 = records.stream().mapToDouble(r -> r.getSpo2().doubleValue()).average().orElse(0);
        int minHR      = records.stream().mapToInt(HealthRecord::getHeartRate).min().orElse(0);
        int maxHR      = records.stream().mapToInt(HealthRecord::getHeartRate).max().orElse(0);
        double minSpo2 = records.stream().mapToDouble(r -> r.getSpo2().doubleValue()).min().orElse(0);
        double maxSpo2 = records.stream().mapToDouble(r -> r.getSpo2().doubleValue()).max().orElse(0);

        BigDecimal bdAvgHR   = BigDecimal.valueOf(avgHR).setScale(1, RoundingMode.HALF_UP);
        BigDecimal bdAvgSpo2 = BigDecimal.valueOf(avgSpo2).setScale(2, RoundingMode.HALF_UP);

        int score        = HealthEvaluator.calcHealthScore(bdAvgHR, bdAvgSpo2);
        String level     = HealthEvaluator.scoreToLevel(score);
        String latestHR  = String.valueOf(records.get(records.size() - 1).getHeartRate());
        BigDecimal latestSpo2 = records.get(records.size() - 1).getSpo2();
        String suggestions = HealthEvaluator.generateSuggestions(
                Integer.parseInt(latestHR), latestSpo2, score);

        // 删除当天已有报告
        healthReportMapper.delete(new LambdaQueryWrapper<HealthReport>()
                .eq(HealthReport::getUserId, userId)
                .eq(HealthReport::getReportDate, LocalDate.now()));

        HealthReport report = new HealthReport();
        report.setUserId(userId);
        report.setAvgHeartRate(bdAvgHR);
        report.setAvgSpo2(bdAvgSpo2);
        report.setMinHeartRate(minHR);
        report.setMaxHeartRate(maxHR);
        report.setMinSpo2(BigDecimal.valueOf(minSpo2).setScale(2, RoundingMode.HALF_UP));
        report.setMaxSpo2(BigDecimal.valueOf(maxSpo2).setScale(2, RoundingMode.HALF_UP));
        report.setHealthScore(score);
        report.setHealthLevel(level);
        report.setSuggestions(suggestions);
        report.setReportDate(LocalDate.now());
        report.setReportContent("{\"recordCount\":" + records.size() + "}");
        healthReportMapper.insert(report);

        return report;
    }

    @Override
    public HealthReport getLatestReport(Long userId) {
        return healthReportMapper.selectLatestByUserId(userId);
    }

    @Override
    public WeeklyChartVO getWeeklyChart(Long userId) {
        List<HealthRecord> records = healthRecordMapper.selectWeekRecords(userId);

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM-dd");

        List<String> dates        = new ArrayList<>();
        List<Integer> heartRates  = new ArrayList<>();
        List<BigDecimal> spo2List = new ArrayList<>();
        List<BigDecimal> temps    = new ArrayList<>();
        List<String> statusList   = new ArrayList<>();

        for (HealthRecord r : records) {
            dates.add(r.getRecordTime().format(fmt));
            heartRates.add(r.getHeartRate());
            spo2List.add(r.getSpo2());
            temps.add(r.getTemperature() != null ? r.getTemperature() : BigDecimal.ZERO);
            statusList.add(r.getStatus());
        }

        WeeklyChartVO vo = new WeeklyChartVO();
        vo.setDates(dates);
        vo.setHeartRates(heartRates);
        vo.setSpo2List(spo2List);
        vo.setTemperatures(temps);
        vo.setStatusList(statusList);

        if (!records.isEmpty()) {
            double avgHR = heartRates.stream().mapToInt(i -> i).average().orElse(0);
            double avgS  = spo2List.stream().mapToDouble(BigDecimal::doubleValue).average().orElse(0);
            vo.setAvgHeartRate(BigDecimal.valueOf(avgHR).setScale(1, RoundingMode.HALF_UP));
            vo.setAvgSpo2(BigDecimal.valueOf(avgS).setScale(2, RoundingMode.HALF_UP));
            long normalDays = statusList.stream().filter("normal"::equals).count();
            vo.setNormalDays((int) normalDays);
        }

        return vo;
    }

    @Override
    public List<HealthRecord> getRecentRecords(Long userId, int limit) {
        return healthRecordMapper.selectList(
                new LambdaQueryWrapper<HealthRecord>()
                        .eq(HealthRecord::getUserId, userId)
                        .eq(HealthRecord::getDeleted, 0)
                        .orderByDesc(HealthRecord::getRecordTime)
                        .last("LIMIT " + limit)
        );
    }
}