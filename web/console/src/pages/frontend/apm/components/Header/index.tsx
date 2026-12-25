import React, { useState, useEffect, useMemo, useRef, useContext } from 'react';
import { getServices, getServicesByProject } from '@/services/trace';
import { Select, type MenuProps } from 'antd';
import styles from './index.module.less';
import { InitTime, InitTime2 } from '../../config';
import { CommonStateContext } from '@/App';

const CACHE_KEY = 'dashboard_apm';
interface Props {
  filter: any;
  onChange: (val) => void;
  refresh?: () => void;
  needRefresh?: boolean;
  needIp?: boolean;
  needMinStep?: boolean;
}

function index(props: Props) {
  const [serviceList, setServiceList] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const { filter, onChange } = props;
  const { businessGroup } = useContext(CommonStateContext);
  // 记录当前请求的项目 id，防止快速切换项目时旧请求响应覆盖新项目列表
  const projectIdRef = useRef<number>();

  useEffect(() => {
    const projectId = businessGroup?.id;
    if (!projectId) {
      setServiceList([]);
      setLoading(false);
      return;
    }
    // 切换项目时立即清空旧列表，避免旧项目的应用名/列表短暂残留
    setServiceList([]);
    setLoading(true);
    projectIdRef.current = projectId;
    getServicesByProject({
      project_id: projectId,
      target_types: 'frontend',
    }).then((res) => {
      // 竞态保护：响应返回时若项目已切换，则丢弃旧数据
      if (projectIdRef.current !== projectId) return;
      const arr = res?.data?.list;
      const list = arr
        ? arr.map((e) => {
            return {
              label: e.target_id,
              value: e.target_id,
            };
          })
        : [];
      setServiceList(list);
      setLoading(false);
    });
  }, [businessGroup?.id]);

  useEffect(() => {
    // 列表加载中不重置，保留从 appList 跳转传入的应用名
    if (loading) return;

    if (!serviceList.length) {
      // 当前项目下没有任何前端应用时，清空已选应用名，避免其他项目的应用名残留
      if (filter?.fe_service_name) {
        onChange({
          ...filter,
          fe_service_name: '',
        });
      }
      return;
    }
    // fe_service_name 为空或不在列表中时，默认取第一条
    const exists = filter?.fe_service_name && serviceList.some((item) => item.value === filter?.fe_service_name);
    if (!exists) {
      onChange({
        ...filter,
        fe_service_name: serviceList[0].value,
      });
    }
  }, [serviceList, filter?.fe_service_name, loading]);

  return (
    <div className={styles.header}>
      <div className={styles.left}>
        <div>
          <span className={styles.label}>应用名:</span>
          <Select
            style={{ width: 200 }}
            showSearch
            value={filter?.fe_service_name}
            options={serviceList}
            placeholder='请选择应用名'
            filterOption={(inputValue, option: any) => option!.value.toUpperCase().indexOf(inputValue.toUpperCase()) !== -1}
            onChange={(val) => {
              onChange({
                ...filter,
                fe_service_name: val,
              });
            }}
          />
        </div>
      </div>
    </div>
  );
}

export default index;
