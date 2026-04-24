package com.health.monitor.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("alert_record")
public class AlertRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String alertType;

    private String alertValue;

    private String alertMsg;

    private Integer isRead;

    private LocalDateTime alertTime;

    @TableLogic
    private Integer deleted;
}
