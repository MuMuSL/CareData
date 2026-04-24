package com.health.monitor.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("health_record")
public class HealthRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Integer heartRate;

    private BigDecimal spo2;

    private BigDecimal temperature;

    /** normal / warning / danger */
    private String status;

    private LocalDateTime recordTime;

    @TableLogic
    private Integer deleted;
}