package com.health.monitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.health.monitor.entity.AlertRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface AlertRecordMapper extends BaseMapper<AlertRecord> {

    @Update("UPDATE alert_record SET is_read = 1 WHERE user_id = #{userId} AND deleted = 0")
    int markAllRead(Long userId);
}