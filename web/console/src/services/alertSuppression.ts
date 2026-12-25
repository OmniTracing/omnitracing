import request from '@/utils/request';
import { RequestMethod } from '@/store/common';

export const getFlappingRule = (groupId: number) => {
  return request(`/api/alerthub/filter/flapping/rule?groupId=${groupId}`, {
    method: RequestMethod.Get,
  });
};

export const updateFlappingRule = ({ groupId, inMinutes, maxChanges, muteMinutes }: { groupId: number; inMinutes: number; maxChanges: number; muteMinutes: number }) => {
  return request(`/api/alerthub/filter/flapping/rule/update?groupId=${groupId}`, {
    method: RequestMethod.Post,
    data: {
      groupId: groupId,
      inMinutes,
      maxChanges,
      muteMinutes,
    },
  });
};

export const getInhibitList = (groupId: number) => {
  return request(`/api/alerthub/filter/inhibit/rule/list?groupId=${groupId}`, {
    method: RequestMethod.Get,
  });
};

export const createInhibit = (data) => {
  return request('/api/alerthub/filter/inhibit/rule/create', {
    method: RequestMethod.Post,
    data: data,
  });
};

export const updateInhibit = (data) => {
  return request('/api/alerthub/filter/inhibit/rule/update', {
    method: RequestMethod.Post,
    data: data,
  });
};

export const deleteInhibit = (ruleId: string) => {
  return request(`/api/alerthub/filter/inhibit/rule/${ruleId}/delete`, {
    method: RequestMethod.Post,
  });
};

export const enableInhibit = (ruleId: string) => {
  return request(`/api/alerthub/filter/inhibit/rule/${ruleId}/enable`, {
    method: RequestMethod.Post,
  });
};

export const disableInhibit = (ruleId: string) => {
  return request(`/api/alerthub/filter/inhibit/rule/${ruleId}/disable`, {
    method: RequestMethod.Post,
  });
};

export const getGroupRule = (groupId: number) => {
  return request(`/api/alerthub/filter/group/rule?groupId=${groupId}`, {
    method: RequestMethod.Get,
  });
};

//
export const updateGroupRule = (data) => {
  return request(`/api/alerthub/filter/group/rule/update`, {
    method: RequestMethod.Post,
    data: data,
  });
};

export const createSilenceRule = (data) => {
  return request(`/api/alerthub/filter/silence/rule/create`, {
    method: RequestMethod.Post,
    data: data,
  });
};

export const updateSilenceRule = (data) => {
  return request(`/api/alerthub/filter/silence/rule/update`, {
    method: RequestMethod.Post,
    data: data,
  });
};

export const getSilenceRuleList = (groupId: number) => {
  return request(`/api/alerthub/filter/silence/rule/list?groupId=${groupId}`, {
    method: RequestMethod.Get,
  });
};

export const deleteSilenceRule = (ruleId) => {
  return request(`/api/alerthub/filter/silence/rule/${ruleId}/delete`, {
    method: RequestMethod.Post,
  });
};

export const enableSilenceRule = (ruleId) => {
  return request(`/api/alerthub/filter/silence/rule/${ruleId}/enable`, {
    method: RequestMethod.Post,
  });
};

export const disableSilenceRule = (ruleId) => {
  return request(`/api/alerthub/filter/silence/rule/${ruleId}/disable`, {
    method: RequestMethod.Post,
  });
};
