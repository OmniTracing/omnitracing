package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * @create 2024/12/5 10:47
 * @description 告警重试异常PO
 */
@TableName("t_alert_retry_error_record")
@Data
public class AlertRetryErrorRecordPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String errorBody;

    private String notifyUsers;

    private Date createTime;

}
