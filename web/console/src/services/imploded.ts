import request from '@/utils/request';
import { RequestMethod } from '@/store/common';

export const getDatasourceApi = () => {
  return request(`/api/alerthub/alert/integration/datasource/list`, {
    method: RequestMethod.Get,
  });
};

export const getIntegrationApi = (params) => {
  return request(`/api/alerthub/alert/integration/config/page`, {
    method: RequestMethod.Get,
    params,
  });
};

export const getDocApi = (type) => {
  return request(`/api/alerthub/alert/integration/datasource/getByType?type=${type}`, {
    method: RequestMethod.Get,
  });
};

export const addIntegrationApi = (data) => {
  return request(`/api/alerthub/alert/integration/config/add`, {
    method: RequestMethod.Post,
    data,
  });
};

export const updateIntegrationApi = (data) => {
  return request(`/api/alerthub/alert/integration/config/update`, {
    method: RequestMethod.Post,
    data,
  });
};

export const deleteIntegrationApi = (id) => {
  return request(`/api/alerthub/alert/integration/config/delete?id=${id}`, {
    method: RequestMethod.Delete,
  });
};

export const getIntegrationDetailApi = (id) => {
  return request(`/api/alerthub/alert/integration/config/get?id=${id}`, {
    method: RequestMethod.Get,
  });
};
