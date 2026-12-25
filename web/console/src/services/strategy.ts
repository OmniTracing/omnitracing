/**
 * 分派策略
 */

import request from '@/utils/request';
import { RequestMethod } from '@/store/common';

export const getDispatcherList = (groupId: any, type?: number) => {
  const typeParam = type !== undefined ? `&type=${type}` : '';
  return request(`/api/alerthub/dispatcher/list?groupId=${groupId}${typeParam}`, {
    method: RequestMethod.Get,
  });
};

export const getBaseConfig = (groupId: any) => {
  return request(`/api/alerthub/dispatcher/getBaseConfig?groupId=${groupId}`, {
    method: RequestMethod.Get,
  });
};

export const addDispatcher = (data) => {
  return request('/api/alerthub/dispatcher/add', {
    method: RequestMethod.Post,
    data,
  });
};

export const updateDispatcher = (data) => {
  return request('/api/alerthub/dispatcher/update', {
    method: RequestMethod.Post,
    data,
  });
};

export const getStrategyDetail = (strategyId) => {
  return request(`/api/alerthub/dispatcher/getOne?strategyId=${strategyId}`, {
    method: RequestMethod.Get,
  });
};

export const updateStatus = (data: { strategyId: number; status: 0 | 1 | 2; groupId: any }) => {
  return request('/api/alerthub/dispatcher/updateStatus', {
    method: RequestMethod.Post,
    data,
  });
};

export const updateOrderNoApi = (data) => {
  return request('/api/alerthub/dispatcher/updateOrderNo', {
    method: RequestMethod.Post,
    data,
  });
};

export const genMockJson = (data) => {
  return request(`/api/alerthub/incident/genMockJson`, {
    method: RequestMethod.Post,
    data,
  });
};
