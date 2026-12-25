import request from '@/utils/request';
import { RequestMethod } from '@/store/common';

export const queryIndicatorData = (params) => {
  return request(`/api/alerthub/aggregation/queryIndicatorData`, {
    method: RequestMethod.Get,
    params,
  });
};

export const queryChartData = (params) => {
  return request(`/api/alerthub/aggregation/queryChartData`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getTop10 = (params) => {
  return request(`/api/alerthub/aggregation/queryTopKAlert`, {
    method: RequestMethod.Get,
    params,
  });
};

export const queryAvailabilityRatio = (params) => {
  return request(`/api/alerthub/aggregation/queryAvailabilityRatio`, {
    method: RequestMethod.Get,
    params,
  });
};

export const queryUserIndicator = (params) => {
  return request(`/api/alerthub/aggregation/queryUserIndicator`, {
    method: RequestMethod.Get,
    params,
  });
};
