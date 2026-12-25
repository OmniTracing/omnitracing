import React, { useState, useEffect, useRef, useCallback } from 'react';
import { getSessionList, getSessionListInfo } from '@/services/trace';
import { parseRange } from '@/components/TimeRangePicker';
import moment from 'moment';
import LeftSearch from './LeftSearch';
import Table from './Table';
import Drawer from './components/Drawer';
import styles from './index.module.less';
import { useQuery, getParamsFromUrl, updateCurrentUrlWithParams } from '@/utils';
import _ from 'lodash';

interface Iprops {
  filter: any;
  initJson: any;
  active?: boolean;
}

function index(props: Iprops) {
  const [tableData, setTableData] = useState([]);
  const [open, setOpen] = useState(false);
  const [curTrace, setCurTrace] = useState('');
  const [startTime, setStartTime] = useState<number>();
  const [endTime, setEndTime] = useState<number>();
  const [searchData, setSearchData] = useState<any>({});
  const [loading, setLoading] = useState(false);
  const timer = useRef<any>(null);
  const leftSearchRef = useRef<any>(null);
  const urlQuery = useQuery();
  const cursor = useRef('');
  const isLoad = useRef(false);
  const hasMore = useRef(false);
  const isInit = useRef(false);
  const { filter, initJson, active = true } = props;

  useEffect(() => {
    debounceFetcher();
  }, [filter]);

  useEffect(() => {
    if (!active && open) {
      closeDrawer();
    }
  }, [active]);

  useEffect(() => {
    if (initJson) {
      if (initJson?.sessionId) {
        onRowClick(initJson?.sessionId);
      }
      leftSearchRef.current.setFields(initJson);
      setSearchData(initJson);
    }
  }, [initJson]);

  const loadMore = (e) => {
    const { scrollHeight, scrollTop, clientHeight } = e.target;
    if (scrollHeight - scrollTop - clientHeight <= 10 && hasMore.current) {
      getTableData(searchData);
    }
  };

  useEffect(() => {
    const table = document.querySelector('.trace-table .ant-table-body');
    table?.addEventListener('scroll', loadMore);
    return () => {
      table?.removeEventListener('scroll', loadMore);
    };
  }, [searchData, filter]);

  const onSearch = (form) => {
    form.validateFields().then((res) => {
      console.log('res', res);
      if (res.sessionId) {
        onRowClick(res.sessionId);
      } else {
        setOpen(false);
        updateCurrentUrlWithParams({ sessionId: null }, false);
      }
      cursor.current = '';
      getTableData(res);
      setSearchData(res);
    });
  };

  const setUrl = (json) => {
    console.log('json', json);
    updateCurrentUrlWithParams(json);
  };

  const getTableData = (formData) => {
    if (isLoad.current) {
      return;
    }
    isLoad.current = true;
    setLoading(true);
    const { span_name, caller_service, caller_method, caller_ip, callee_service, callee_method, callee_ip, tags, time, sessionId, uid, url } =
      formData;
    const params: any = {
      namespace: filter.namespace,
      service_name: filter.fe_service_name,
      span_name,
      caller_service,
      caller_method,
      caller_ip,
      callee_service,
      callee_method,
      callee_ip,
      cursor: cursor.current,
      limit: 20,
      uid,
      url,
    };
    if (tags?.length) {
      let tagsCopy = tags.filter((e) => e.name != '' || e.values.length > 0);
      params.tags = tagsCopy;
    }
    if (filter.range) {
      let parseTime = parseRange(filter.range);
      params.start_time = moment(parseTime.start).valueOf();
      params.end_time = moment(parseTime.end).valueOf();
      setStartTime(params.start_time);
      setEndTime(params.end_time);
    }
    if (time?.start) {
      params.duration_gte = Number(time.start);
    }
    if (time?.end) {
      params.duration_lte = Number(time.end);
    }
    if (!cursor.current) {
      setTableData([]);
    }
    getSessionList(params)
      .then((res) => {
        isInit.current = false;
        let trace_ids = res?.data?.trace_ids || [];
        let cursorIndex = res?.data?.cursor;
        let newData = trace_ids.map((e) => {
          return {
            id: e,
          };
        });
        if (!trace_ids.length) {
          setLoading(false);
          isLoad.current = false;
          hasMore.current = false;
          return;
        } else {
          // 接口返回了 cursor 才说明还有下一页
          hasMore.current = !!cursorIndex;
        }
        if (cursor.current) {
          setTableData((old) => old.concat(newData));
        } else {
          setTableData(newData);
        }
        cursor.current = cursorIndex;
        // setTableData(res?.data || []);
        setLoading(false);
        getSessionListInfo({
          trace_ids,
          start_time: params.start_time,
          end_time: params.end_time,
          namespace: filter.namespace,
          service_name: filter.fe_service_name,
        }).then((res) => {
          let data = res?.sessions;
          isLoad.current = false;
          setTableData((old: any) => {
            let copy = _.cloneDeep(old);
            copy.forEach((e, i) => {
              let item = data[e.id];
              if (item) {
                copy[i] = item;
              }
            });
            return copy;
          });
        });
      })
      .catch(() => {
        isLoad.current = false;
        setLoading(false);
      });
    let paramsClone = _.cloneDeep(params);
    if (sessionId) {
      paramsClone.sessionId = sessionId;
    }
    paramsClone.time = time;
    paramsClone.range = filter.range;
    for (const key in paramsClone) {
      if (!paramsClone[key]) {
        delete paramsClone[key];
      }
    }
    setUrl(paramsClone);
  };

  const debounceFetcher = () => {
    if (isInit.current) {
      return;
    }
    clearTimeout(timer.current);
    timer.current = setTimeout(() => {
      cursor.current = '';
      isInit.current = true;
      getTableData(searchData);
    }, 800);
  };

  // const debounceFetcher = useCallback(debounce(getTableData, 800), [filter]);

  const onRowClick = (id) => {
    let param: any = {};
    param.sessionId = id;
    setUrl(param);
    setCurTrace(id);
    setOpen(true);
  };

  const closeDrawer = () => {
    updateCurrentUrlWithParams({ sessionId: null }, false);
    if (!searchData?.traceId) {
      let json: any = urlQuery.get('json');
      if (json) {
        json = decodeURIComponent(json);
        json = JSON.parse(json);
        delete json.traceId;
        setUrl(json);
      }
    }
    setOpen(false);
  };

  return (
    <div style={{ height: 'calc(100vh - 215px)' }}>
      <div className={styles.container}>
        <div className={styles.content}>
          <div className={styles.flex}>
            <div className={styles.wrapper}>
              <div className={styles.left}>
                <LeftSearch ref={leftSearchRef} onSearch={onSearch} filter={filter} service={filter.fe_service_name} />
              </div>
              <div className={styles.right}>
                <Table data={tableData} onRowClick={onRowClick} loading={loading} service={filter.fe_service_name} />
              </div>
            </div>
          </div>
        </div>
      </div>
      <Drawer
        traceId={curTrace}
        open={open}
        onClose={closeDrawer}
        traceType='frontend'
        namespace={filter.namespace}
        start_time={startTime}
        end_time={endTime}
        restoreLinkedTrace
      />
    </div>
  );
}

export default index;
