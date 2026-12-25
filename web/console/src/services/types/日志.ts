/* prettier-ignore-start */
/* tslint:disable */
/* eslint-disable */

/* 该文件由 yapi-to-typescript 自动生成，请勿直接修改！！！ */

// @ts-ignore
type FileData = File;

/**
 * 接口 [趋势直方图数据↗](OmniTracing API) 的 **请求类型**
 *
 * @分类 [日志↗](OmniTracing API)
 * @请求头 `POST /api/api/n9e/log/hitstat`
 */
export interface ApiApiN9eLogHitstatRequest {
  /**
   * 查询语法
   */
  query: string;
  /**
   * 起始时间
   */
  start: string;
  /**
   * 结束时间
   */
  end: string;
  /**
   * 聚合维度字段
   */
  field: string;
  /**
   * 步长， 单位秒
   */
  step: string;
}

/**
 * 接口 [趋势直方图数据↗](OmniTracing API) 的 **返回类型**
 *
 * @分类 [日志↗](OmniTracing API)
 * @请求头 `POST /api/api/n9e/log/hitstat`
 */
export interface ApiApiN9eLogHitstatResponse {
  /**
   * 聚合分组
   */
  hits?: {
    /**
     * 聚合维度
     */
    fields: {
      _stream?: string;
    };
    /**
     * 时间轴
     */
    timestamps: number[];
    /**
     * 数据点
     */
    values: number[];
    total: number;
  }[];
}

/**
 * 接口 [获取可用字段列表↗](OmniTracing API) 的 **请求类型**
 *
 * @分类 [日志↗](OmniTracing API)
 * @请求头 `POST /api/api/n9e/log/field_names`
 */
export interface ApiApiN9eLogFieldNamesRequest {
  /**
   * 查询语法
   */
  query: string;
  /**
   * 起始时间
   */
  start: string;
  /**
   * 结束时间
   */
  end: string;
}

/**
 * 接口 [获取可用字段列表↗](OmniTracing API) 的 **返回类型**
 *
 * @分类 [日志↗](OmniTracing API)
 * @请求头 `POST /api/api/n9e/log/field_names`
 */
export interface ApiApiN9eLogFieldNamesResponse {
  values?: {
    /**
     * 字段名
     */
    value: string;
    /**
     * 命中记录数统计
     */
    hits: number;
  }[];
}

/**
 * 接口 [获取字段值枚举 For 查询构造器提取条件值↗](OmniTracing API) 的 **请求类型**
 *
 * @分类 [日志↗](OmniTracing API)
 * @请求头 `POST /api/api/n9e/log/field_values`
 */
export interface ApiApiN9eLogFieldValuesRequest {
  /**
   * 查询语法
   */
  query: string;
  /**
   * 起始时间
   */
  start: string;
  /**
   * 结束时间
   */
  end: string;
  /**
   * 查询目标字段
   */
  field: string;
  limit: string;
}

/**
 * 接口 [获取字段值枚举 For 查询构造器提取条件值↗](OmniTracing API) 的 **返回类型**
 *
 * @分类 [日志↗](OmniTracing API)
 * @请求头 `POST /api/api/n9e/log/field_values`
 */
export interface ApiApiN9eLogFieldValuesResponse {
  values?: {
    /**
     * 字段值
     */
    value: string;
  }[];
}

/**
 * 接口 [Tail Log↗](OmniTracing API) 的 **请求类型**
 *
 * @分类 [日志↗](OmniTracing API)
 * @请求头 `POST /api/api/n9e/log/tail`
 */
export interface ApiApiN9eLogTailRequest {
  /**
   * 查询语法
   */
  query: string;
  /**
   * 起始时间
   */
  start: string;
  /**
   * 结束时间
   */
  end: string;
}

/**
 * 接口 [Tail Log↗](OmniTracing API) 的 **返回类型**
 *
 * @分类 [日志↗](OmniTracing API)
 * @请求头 `POST /api/api/n9e/log/tail`
 */
export interface ApiApiN9eLogTailResponse {
  idx?: number;
  hasMore?: boolean;
  log?: {
    _time?: string;
    _stream_id?: string;
    _stream?: string;
    _msg?: string;
    'eagleeye.version'?: string;
    'service.instance.id'?: string;
    'service.name'?: string;
    'service.namespace'?: string;
    severity?: string;
  };
}

/**
 * 接口 [Query Log↗](OmniTracing API) 的 **请求类型**
 *
 * @分类 [日志↗](OmniTracing API)
 * @请求头 `POST /api/api/n9e/log/query`
 */
export interface ApiApiN9eLogQueryRequest {
  /**
   * 查询语法
   */
  query: string;
  /**
   * 起始时间 [start, end).
   */
  start: string;
  /**
   * 结束时间 [start, end).
   */
  end: string;
  /**
   * 查询批次大小
   */
  limit: string;
  /**
   * 游标
   */
  offset: string;
  /**
   * 排序方式, 0: asc 1:desc
   */
  sortType: string;
}

/**
 * 接口 [Query Log↗](OmniTracing API) 的 **返回类型**
 *
 * @分类 [日志↗](OmniTracing API)
 * @请求头 `POST /api/api/n9e/log/query`
 */
export interface ApiApiN9eLogQueryResponse {
  idx?: number;
  hasMore?: boolean;
  log?: {
    /**
     * tag 非固定属性
     */
    _time?: string;
    /**
     * tag 非固定属性
     */
    _stream_id?: string;
    /**
     * tag 非固定属性
     */
    _stream?: string;
    /**
     * tag 非固定属性
     */
    _msg?: string;
    /**
     * tag 非固定属性
     */
    'eagleeye.version'?: string;
    /**
     * tag 非固定属性
     */
    'service.instance.id'?: string;
    /**
     * tag 非固定属性
     */
    'service.name'?: string;
    /**
     * tag 非固定属性
     */
    'service.namespace'?: string;
    /**
     * tag 非固定属性
     */
    severity?: string;
  };
}

/* prettier-ignore-end */
