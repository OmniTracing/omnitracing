package io.omnitracing.alerthub.dto.n9e;

import lombok.Data;

/**
 * @create 2025/3/28 11:26
 */
@Data
public class TopologyDepends {

    private String nodeName;
    private String nodeType;
    private String calledNodeName;
    private String calledNodeType;
}
