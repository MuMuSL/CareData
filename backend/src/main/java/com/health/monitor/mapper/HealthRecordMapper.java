package com.health.monitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.health.monitor.entity.HealthRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface HealthRecordMapper extends BaseMapper<HealthRecord> {

    @Select("SELECT * FROM health_record WHERE user_id = #{userId} AND deleted = 0 " +
            "AND record_time >= DATE_SUB(NOW(), INTERVAL 7 DAY) ORDER BY record_time ASC")
    List<HealthRecord> selectWeekRecords(Long userId);

    @Select("SELECT * FROM health_record WHERE user_id = #{userId} AND deleted = 0 " +
            "ORDER BY record_time DESC LIMIT 1")
    HealthRecord selectLatest(Long userId);
}