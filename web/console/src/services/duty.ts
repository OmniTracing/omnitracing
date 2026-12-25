import request from '@/utils/request';
import { RequestMethod } from '@/store/common';

export const dutyListApi = (params) => {
  return request('/api/alerthub/dutySchedule/page', {
    method: RequestMethod.Get,
    params,
  });
};

export const dutyAddApi = (data) => {
  return request('/api/alerthub/dutySchedule/add', {
    method: RequestMethod.Post,
    data,
  });
};

export const dutyDeleteApi = (params) => {
  return request('/api/alerthub/dutySchedule/delete', {
    method: RequestMethod.Delete,
    params,
  });
};

export const dutyUpdateApi = (data) => {
  return request('/api/alerthub/dutySchedule/update', {
    method: RequestMethod.Post,
    data,
  });
};

export const getDutyRuleApi = (params) => {
  return request('/api/alerthub/dutyScheduleRule/list', {
    method: RequestMethod.Get,
    params,
  });
};

export const addDutyRuleApi = (data) => {
  return request('/api/alerthub/dutyScheduleRule/add', {
    method: RequestMethod.Post,
    data,
  });
};

export const updateDutyRuleApi = (data) => {
  return request('/api/alerthub/dutyScheduleRule/update', {
    method: RequestMethod.Post,
    data,
  });
};

export const deleteDutyRuleApi = (params) => {
  return request('/api/alerthub/dutyScheduleRule/delete', {
    method: RequestMethod.Delete,
    params,
  });
};
