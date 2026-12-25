package io.omnitracing.alerthub.web.controller.resp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @create 2024/1/4 15:42
 * @description 和前端约定好的下拉框映射对象
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SelectionItemVO {

    /**
     * 下拉框展示的标签值
     */
    private String label;

    /**
     * 前端实际传递的值
     */
    private Object value;
}
