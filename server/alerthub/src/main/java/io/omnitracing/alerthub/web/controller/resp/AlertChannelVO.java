package io.omnitracing.alerthub.web.controller.resp;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * @create 2024/1/4 15:21
 * @description
 */
@Data
@AllArgsConstructor
public class AlertChannelVO {

    private int id;

    private String name;
}
