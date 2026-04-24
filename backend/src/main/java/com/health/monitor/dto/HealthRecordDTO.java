package com.health.monitor.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class HealthRecordDTO {

    @NotNull(message = "心率不能为空")
    private Integer heartRate;

    @NotNull(message = "血氧不能为空")
    private BigDecimal spo2;

    private BigDecimal temperature;
}
