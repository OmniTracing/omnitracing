package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("busi_group")
public class BizGroupPO {

    private Long id;
    private String name;
    private Integer projectId;
    private String labelEnable;
    private String labelValue;

    private long createAt;
    private String createBy;
    private long updateAt;
    private String updateBy;

}
