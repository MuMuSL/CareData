package com.health.monitor.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("health_report")
public class HealthReport {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private BigDecimal avgHeartRate;

    private BigDecimal avgSpo2;

    private Integer minHeartRate;

    private Integer maxHeartRate;

    private BigDecimal minSpo2;

    private BigDecimal maxSpo2;

    private Integer healthScore;

    /** excellent / good / fair / poor */
    private String healthLevel;

    private String reportContent;

    private String suggestions;

    private LocalDate reportDate;

    @TableLogic
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
