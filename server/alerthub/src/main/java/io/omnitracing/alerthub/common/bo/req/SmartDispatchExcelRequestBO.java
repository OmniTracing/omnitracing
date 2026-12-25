package io.omnitracing.alerthub.common.bo.req;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * @create 2024/2/21 20:39
 * @description
 */
@Data
public class SmartDispatchExcelRequestBO {

    @ExcelProperty(value = "username")
    private String username;

    @ExcelProperty(value = "service_name")
    private String serviceName;

    @ExcelProperty(value = "http_url")
    private String httpUrl;

    @ExcelProperty(value = "dubbo_api")
    private String dubboApi;

    @ExcelProperty(value = "ip")
    private String ip;
}
