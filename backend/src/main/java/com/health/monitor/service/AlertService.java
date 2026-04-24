package com.health.monitor.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.health.monitor.entity.AlertRecord;
import com.health.monitor.mapper.AlertRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AlertService {

    private final AlertRecordMapper alertRecordMapper;

    public void saveAlert(Long userId, String type, String value, String msg) {
        AlertRecord alert = new AlertRecord();
        alert.setUserId(userId);
        alert.setAlertType(type);
        alert.setAlertValue(value);
        alert.setAlertMsg(msg);
        alert.setIsRead(0);
        alert.setAlertTime(LocalDateTime.now());
        alertRecordMapper.insert(alert);
    }

    public List<AlertRecord> getUnreadAlerts(Long userId) {
        return alertRecordMapper.selectList(
                new LambdaQueryWrapper<AlertRecord>()
                        .eq(AlertRecord::getUserId, userId)
                        .eq(AlertRecord::getIsRead, 0)
                        .eq(AlertRecord::getDeleted, 0)
                        .orderByDesc(AlertRecord::getAlertTime)
        );
    }

    public List<AlertRecord> getAllAlerts(Long userId) {
        return alertRecordMapper.selectList(
                new LambdaQueryWrapper<AlertRecord>()
                        .eq(AlertRecord::getUserId, userId)
                        .eq(AlertRecord::getDeleted, 0)
                        .orderByDesc(AlertRecord::getAlertTime)
                        .last("LIMIT 50")
        );
    }

    public void markAllRead(Long userId) {
        alertRecordMapper.markAllRead(userId);
    }
}