package com.health.monitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.health.monitor.entity.HealthReport;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface HealthReportMapper extends BaseMapper<HealthReport> {

    @Select("SELECT * FROM health_report WHERE user_id = #{userId} AND deleted = 0 " +
            "ORDER BY report_date DESC LIMIT 1")
    HealthReport selectLatestByUserId(Long userId);
}
