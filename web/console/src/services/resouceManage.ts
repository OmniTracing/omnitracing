import request from '@/utils/request';
import { RequestMethod } from '@/store/common';

export const getResourceList = function (params) {
  return request(`/api/alerthub/subscribe/resource/list`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getResourceType = function () {
  return request(`/api/alerthub/subscribe/resource/resourceType`, {
    method: RequestMethod.Get,
  });
};

export const getResourceName = function (type) {
  return request(`/api/alerthub/subscribe/resource/resourceName?resourceType=${type}`, {
    method: RequestMethod.Get,
  });
};

export const subscribeApi = (data) => {
  return request(`/api/alerthub/subscribe/resource/doSubscribe`, {
    method: RequestMethod.Post,
    data,
  });
};

export const unSubscribeApi = (data) => {
  return request(`/api/alerthub/subscribe/resource/unSubscribe`, {
    method: RequestMethod.Post,
    data,
  });
};

export const getMySubscribe = function (params) {
  return request(`/api/alerthub/subscribe/resource/queryMySubscribe`, {
    method: RequestMethod.Get,
    params,
  });
};
