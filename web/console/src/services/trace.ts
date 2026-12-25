import request from '@/utils/request';
import { RequestMethod } from '@/store/common';

export const getTraceData = (params) => {
  return request(`/api/n9e/trace/getTraceData`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getFrontendTraceData = (params) => {
  return request(`/api/n9e/trace/frontend/getTraceData`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getTraceList = (data) => {
  return request(`/api/n9e/trace/findTraceIds/v2`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getTraceListInfo = (data) => {
  return request(`/api/n9e/trace/getTraceIdx`, {
    method: RequestMethod.Post,
    data,
  });
};

// LLM 会话检索：返回按会话开始时间排序的 conversation id 与游标
export const findConversationIds = (data) => {
  return request(`/api/n9e/trace/findConversationIds/v2`, {
    method: RequestMethod.Post,
    data,
  });
};

// LLM 会话详情：按 conversation id 批量加载会话 Trace
export const listLLMConversations = (data) => {
  return request(`/api/n9e/trace/listLLMConversations`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getSessionList = (data) => {
  return request(`/api/n9e/trace/frontend/session_ids`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getSessionListInfo = (data) => {
  return request(`/api/n9e/trace/frontend/getTraceIdx`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getServices = () => {
  return request(`/api/n9e/trace/getServices`, {
    method: RequestMethod.Get,
  });
};

export const getServices2 = (params) => {
  return request(`/api/n9e/paas-monitor/list-service`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getServicesByProject = (params) => {
  return request(`/api/n9e/apm/app_list`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getMetricPromQl = (params) => {
  return request(`/api/n9e/metric-group/metric-prom-ql`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getOperations = (params) => {
  return request(`/api/n9e/trace/getOperations`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getServiceList = (data) => {
  return request(`/api/n9e/trace/listServiceName`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getTagKeyApi = (data) => {
  return request(`/api/n9e/trace/labelTagKey`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getTagValueApi = (data) => {
  return request(`/api/n9e/trace/labelTagValue`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getCollectorConfig = (params) => {
  return request(`/api/n9e/trace/agent-collector/lastConfig`, {
    method: RequestMethod.Get,
    params,
  }).then((res) => res?.dat);
};

export const geConfigRecordApi = (params) => {
  return request(`/api/n9e/trace/agent-collector/configRecord`, {
    method: RequestMethod.Get,
    params,
  }).then((res) => res?.dat);
};

export const setTraceConfig = (data) => {
  return request(`/api/n9e/trace/agent-collector/config`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getQueryQl = (params) => {
  return request(`/api/n9e/trace/agent/monitorQueryQL`, {
    method: RequestMethod.Get,
    params,
  }).then((res) => res?.dat);
};

export const getPromData = (params) => {
  return request(`api/n9e/proxy/1/api/v1/query_range`, {
    method: RequestMethod.Get,
    params,
    silence: true,
  }).then((res) => res.data);
};

export const getMetricInfo = (params) => {
  return request(`/api/n9e/metric-group/metric-alert-config-info`, {
    method: RequestMethod.Get,
    params,
  }).then((res) => res?.dat);
};

export const getPolicyList = (params) => {
  return request(`/api/n9e/trace/agent-collector/samplingPolicy`, {
    method: RequestMethod.Get,
    params,
  }).then((res) => res?.dat);
};

export const getPolicyOption = (params) => {
  return request(`/api/n9e/trace/agent-collector/samplingPolicyOption`, {
    method: RequestMethod.Get,
    params,
  }).then((res) => res?.dat);
};

export const getPolicyDraft = (params) => {
  return request(`/api/n9e/trace/agent-collector/samplingPolicyDraft`, {
    method: RequestMethod.Get,
    params,
  }).then((res) => res?.dat);
};

export const saveSamplingPolicy = (data) => {
  return request(`/api/n9e/trace/agent-collector/saveSamplingPolicyDraft`, {
    method: RequestMethod.Post,
    data,
  });
};

export const publishSamplingPolicy = (data) => {
  return request(`/api/n9e/trace/agent-collector/publishSamplingPolicy`, {
    method: RequestMethod.Post,
    data,
  });
};

export const genPolicyDescribe = (data) => {
  return request(`/api/n9e/trace/agent-collector/genDescribe`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getPolicyRecord = (params) => {
  return request(`/api/n9e/trace/agent-collector/samplingPolicyRecord`, {
    method: RequestMethod.Get,
    params,
  }).then((res) => res?.dat);
};

// 提交新监控对象注册
export const submitMonitorObject = (data) => {
  return request(`/api/n9e/apm/app_add`, {
    method: RequestMethod.Post,
    data,
  });
};

// 获取前端应用 UV 统计
export const getUvStats = (params) => {
  return request(`/api/n9e/trace/frontend/uv-stats`, {
    method: RequestMethod.Get,
    params,
  });
};
