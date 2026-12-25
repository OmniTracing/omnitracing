import request from '@/utils/request';
import { RequestMethod } from '@/store/common';

export const getPaasKeyApi = function (params) {
  return request(`/api/alerthub/paasAppKey/page`, {
    method: RequestMethod.Get,
    params,
  });
};

export const addPaasKeyApi = function (data) {
  return request(`/api/alerthub/paasAppKey/add`, {
    method: RequestMethod.Post,
    data,
  });
};

export const deletePaasKeyApi = function (params) {
  return request(`/api/alerthub/paasAppKey/delete`, {
    method: RequestMethod.Delete,
    params,
  });
};

export const updatePaasKeyApi = function (data) {
  return request(`/api/alerthub/paasAppKey/update`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getPaasInstanceApi = function (params) {
  return request(`/api/alerthub/paasInstance/page`, {
    method: RequestMethod.Get,
    params,
  });
};

export const updatePaasInstanceApi = function (data) {
  return request(`/api/alerthub/paasInstance/update`, {
    method: RequestMethod.Post,
    data,
  });
};

export const deletePaasInstanceApi = function (params) {
  return request(`/api/alerthub/paasInstance/delete`, {
    method: RequestMethod.Delete,
    params,
  });
};

export const getTencentInstanceApi = function (params) {
  return request(`/api/alerthub/paasInstance/queryTencentInstance`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getlistRegionApi = function (params) {
  return request(`/api/alerthub/paasInstance/listRegion`, {
    method: RequestMethod.Get,
    params,
  });
};

export const addPaasInstanceApi = function (data) {
  return request(`/api/alerthub/paasInstance/add`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getTraceData = function (params) {
  return request(`/api/n9e/paas-monitor/trace-data`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getTraceDataDetail = function (params) {
  return request(`/api/n9e/paas-monitor/service-detail`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getServicelistApi = function (params) {
  return request(`/api/alerthub/service/list`, {
    method: RequestMethod.Get,
    params,
  });
};

export const savePassRelationApi = function (data) {
  return request(`/api/alerthub/relationSvrPaas/save`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getListInstanceTypeApi = function (params) {
  return request(`/api/alerthub/paasInstance/listInstanceType`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getListServiceMap = function (params) {
  return request(`/api/alerthub/relationSvrPaas/listServiceMap`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getMetricsMap = function (params) {
  return request(`/api/alerthub/paasMetric/metrics`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getMonitorData = function (params) {
  return request(`/api/n9e/paasMetric/monitorData`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getPaasByIpAndPort = function (params) {
  return request(`/api/alerthub/paasInstance/getByIpAndPort`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getTraceOption = function () {
  return request(`/api/n9e/paas-monitor/trace-data-option`, {
    method: RequestMethod.Get,
  });
};
