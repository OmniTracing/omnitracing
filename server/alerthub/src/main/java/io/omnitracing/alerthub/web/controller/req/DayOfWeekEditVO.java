package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

import java.util.List;

/**
 * @create 2024/1/3 10:33
 * @description 日期编辑对象
 */
@Data
public class DayOfWeekEditVO {

    private List<DayOfWeekEditItemVO> dayOfWeekEditItemVOS;

}
