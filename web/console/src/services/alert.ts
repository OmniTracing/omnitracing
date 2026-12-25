import request from '@/utils/request';
import { RequestMethod } from '@/store/common';

export const getAlertList = (params) => {
  return request(`/api/alerthub/alert/list`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getAlertDetail = (alertId) => {
  return request(`/api/alerthub/alert/info/${alertId}`, {
    method: RequestMethod.Get,
  });
};

export const getIncidentst = (data) => {
  return request(`/api/alerthub/incident/list`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getIncidentDetail = (id) => {
  return request(`/api/alerthub/incident/info/${id}`, {
    method: RequestMethod.Get,
  });
};

export const getIncidentAlertlist = (params) => {
  return request(`/api/alerthub/incident/alert/list`, {
    method: RequestMethod.Get,
    params,
  });
};

export const claimIncident = (data) => {
  return request('/api/alerthub/incident/ack', {
    method: RequestMethod.Post,
    data,
  });
};

export const wakeIncident = (data) => {
  return request('/api/alerthub/incident/wake', {
    method: RequestMethod.Post,
    data,
  });
};

export const closeIncident = (data) => {
  return request('/api/alerthub/incident/close', {
    method: RequestMethod.Post,
    data,
  });
};

export const snoozeIncident = (data) => {
  return request('/api/alerthub/incident/snooze', {
    method: RequestMethod.Post,
    data,
  });
};

export const operateList = (id) => {
  return request(`/api/alerthub/audit/feed?refId=${id}`, {
    method: RequestMethod.Get,
  });
};

export const changeFollower = (data) => {
  return request('/api/alerthub/dispatcher/changeFollower/', {
    method: RequestMethod.Post,
    data,
  });
};

export const alertTemplateList = (params) => {
  return request('/api/alerthub/template/list', {
    method: RequestMethod.Get,
    params,
  });
};

export const alertTemplateDetail = (id) => {
  return request(`/api/alerthub/template/detail?id=${id}`, {
    method: RequestMethod.Get,
  });
};

export const addAlertTemplate = (data) => {
  return request(`/api/alerthub/template/add`, {
    method: RequestMethod.Post,
    data,
  });
};

export const updatealertTemplate = (data) => {
  return request(`/api/alerthub/template/update`, {
    method: RequestMethod.Post,
    data,
  });
};

export const deleteAlertTemplate = (data) => {
  return request(`/api/alerthub/template/removeById`, {
    method: RequestMethod.Post,
    data,
  });
};

export const templateNotify = (data) => {
  return request(`/api/alerthub/template/mockNotify`, {
    method: RequestMethod.Post,
    data,
  });
};

export const templateConfig = (data) => {
  return request(`/api/alerthub/commonConfig/list`, {
    method: RequestMethod.Post,
    data,
  });
};

export const mockNotify = (data) => {
  return request(`/api/alerthub/template/mockNotify`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getTemplateProperties = () => {
  return request(`/api/alerthub/template/getTemplateProperties`, {
    method: RequestMethod.Get,
  });
};

export const getAppListApi = (params) => {
  return request(`/api/n9e/apm/applications`, {
    method: RequestMethod.Get,
    params,
  });
};

// 编辑 APM 应用基础信息（别名、仓库地址、归属组别）
export const updateApmApplication = (data) => {
  return request(`/api/n9e/apm/app_update`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getEventCenterEventsApi = (_params?: Record<string, unknown>) => {
  return Promise.resolve({ dat: { data: { list: [] } }, success: true });
};

/**
 * AI 诊断报告(YAPI 277824)
 * GET /api/incident/analysis/summary?incidentid=xxx
 * 返回: { data: { analysisSummary: string } }
 */
export const getIncidentAnalysisSummary = (params: { incidentid: string; pageNo?: number; pageSize?: number }) => {
  return request(`/api/alerthub/incident/analysis/summary`, {
    method: RequestMethod.Get,
    params,
  });
};
