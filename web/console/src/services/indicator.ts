import request from '@/utils/request';
import { RequestMethod } from '@/store/common';

export const getIndicatorList = function (params: object) {
  return request(`/api/n9e/metric-group/list`, {
    method: RequestMethod.Get,
    params: params,
  });
};

export const getIndicatorConfig = function () {
  return request(`/api/n9e/metric-group/options`, {
    method: RequestMethod.Get,
  });
};

export const deleteIndicatorGroup = function (id: number) {
  return request(`/api/n9e/metric-group/${id}`, {
    method: RequestMethod.Delete,
  });
};

export const getMetricListApi = function (params) {
  return request(`/api/n9e/metric-data/reported-metric`, {
    method: RequestMethod.Get,
    params: params,
  });
};

export const getLabelListApi = function (params) {
  return request(`/api/n9e/metric-data/reported-label`, {
    method: RequestMethod.Get,
    params: params,
  });
};

export const getSystemLabel = function () {
  return request(`/api/n9e/metric-group/system-label`, {
    method: RequestMethod.Get,
  });
};

export const createMetricGroupApi = function (params) {
  return request(`/api/n9e/metric-group`, {
    method: RequestMethod.Post,
    data: params,
  });
};

export const getGroupDetail = function (id) {
  return request(`/api/n9e/metric-group/${id}`, {
    method: RequestMethod.Get,
  });
};

export const editIndicatorGroup = function (data) {
  return request(`/api/n9e/metric-group`, {
    method: RequestMethod.Put,
    data: data,
  });
};

export const editIndicatorLabel = function (data) {
  return request(`/api/n9e/metric-group/label`, {
    method: RequestMethod.Put,
    data: data,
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

export const updateCheckMetric = function (params) {
  return request(`/api/n9e/metric-group/metric/update-check`, {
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

export const getRelateRule = function (params) {
  return request(`/api/n9e/dashboard/relate-alert-rule`, {
    method: RequestMethod.Get,
    params: params,
  });
};

export const getAlertRuleQuery = function (params) {
  return request(`/api/n9e/metric-data/alert-rule-query`, {
    method: RequestMethod.Post,
    data: params,
  });
};

export const getAlertRuleQl = function (params) {
  return request(`/api/n9e/metric-group/gen-alert-ql`, {
    method: RequestMethod.Post,
    data: params,
  });
};
