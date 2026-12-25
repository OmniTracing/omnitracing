package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * @create 2024/2/20 20:04
 * @description 智能分派关联PO
 */
@TableName("hub_alert_dispatch_relation")
@Data
public class HubAlertDispatchRelationPO extends BaseEntity{

    //服务名
    private String serviceName;
    //http接口
    private String httpUrl;
    // RPC interface identifier, e.g. com.example.service.UserService#getUser
    private String dubboApi;
    //机器ip地址
    private String ip;
    //故障对应负责人
    private Long userId;
    //组别id
    private Long groupId;

}
