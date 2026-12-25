import request from '@/utils/request';
import { RequestMethod } from '@/store/common';

export const getDataBaseList = function (params: object) {
  return request(`/api/n9e/slow-sql/list-database`, {
    method: RequestMethod.Get,
    params: params,
  });
};

export const getSqlTemplateList = function (params: object) {
  return request(`/api/n9e/slow-sql/list-sql-template`, {
    method: RequestMethod.Get,
    params: params,
  });
};

export const getExecuteCount = function (params: object) {
  return request(`/api/n9e/slow-sql/chat/execute-count`, {
    method: RequestMethod.Get,
    params: params,
  });
};

export const getExecuteCost = function (params: object) {
  return request(`/api/n9e/slow-sql/chat/time-cost`, {
    method: RequestMethod.Get,
    params: params,
  });
};

export const getSlowSqlListApi = function (params: object) {
  return request(`/api/n9e/slow-sql/list`, {
    method: RequestMethod.Get,
    params: params,
  });
};

export const getIndicatorConfig = function () {
  return request(`/api/n9e/metric-group/options`, {
    method: RequestMethod.Get,
  });
};

export const getMetricListApi = function (params) {
  return request(`/api/n9e/metric-data/reported-metric`, {
    method: RequestMethod.Get,
    params: params,
  });
};

export const addIndicator = function (data: string) {
  return request(`/api/n9e/metric-descriptions`, {
    method: RequestMethod.Post,
    data: { data },
  });
};

export const addIndicatorLabel = function (params) {
  return request(`/api/n9e/metric-group/label`, {
    method: RequestMethod.Post,
    data: params,
  });
};

export const deleteIndicatorLabel = function (id: number) {
  return request(`/api/n9e/metric-group/label/${id}`, {
    method: RequestMethod.Delete,
  });
};

export const addIndicatorMetric = function (params) {
  return request(`/api/n9e/metric-group/metric`, {
    method: RequestMethod.Post,
    data: params,
  });
};

export const editIndicatorMetric = function (data) {
  return request(`/api/n9e/metric-group/metric`, {
    method: RequestMethod.Put,
    data: data,
  });
};

export const deleteIndicatorMetric = function (id: number) {
  return request(`/api/n9e/metric-group/metric/${id}`, {
    method: RequestMethod.Delete,
  });
};

export const getLabelValueApi = function (params) {
  return request(`/api/n9e/metric-data/label-values`, {
    method: RequestMethod.Post,
    data: params,
  });
};

export const getChartDataApi = function (params) {
  return request(`/api/n9e/metric-data/query`, {
    method: RequestMethod.Post,
    data: params,
  });
};

export const getSlowSqlApi = function (params) {
  return request(`/api/n9e/slow-sql/detail`, {
    method: RequestMethod.Get,
    params: params,
  });
};

export const getSqlAdviceApi = function (params) {
  return request(`/api/alerthub/slowSql/getSqlAdvice`, {
    method: RequestMethod.Get,
    params: params,
  });
};
