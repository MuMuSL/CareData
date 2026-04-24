package com.health.monitor.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Data
public class WeeklyChartVO {
    private List<String> dates;
    private List<Integer> heartRates;
    private List<BigDecimal> spo2List;
    private List<BigDecimal> temperatures;
    private List<String> statusList;
    /** 本周平均心率 */
    private BigDecimal avgHeartRate;
    /** 本周平均血氧 */
    private BigDecimal avgSpo2;
    /** 本周正常天数 */
    private Integer normalDays;
}