import React, { useState, useEffect, useMemo, useRef, useCallback } from 'react';
import { Select, Space, Button, Card, Row, Col, Table, Input, Tabs, DatePicker, Divider } from 'antd';
import { EyeOutlined } from '@ant-design/icons';
import SidebarDrawer from './SidebarDrawer';

import Highcharts from 'highcharts';
import HighchartsReact from 'highcharts-react-official';
import { debounce, set } from 'lodash';
import moment from 'moment';
import { getDataBaseList, getExecuteCount, getExecuteCost, getSlowSqlListApi, getSqlTemplateList } from '@/services/sql';
import styles from './index.module.less';
import { getTimeRange, getParamsFromUrl } from '@/utils';

interface SlowSqlProps {
  filter?: any;
  onChange?: (filter: any) => void;
}

function alignArraysByTimeStamp(arr1, arr2, valueKey = 'value') {
  // 步骤 1：提取两个数组中所有不重复的 timeStamp，按时间排序（升序）
  const allTimeStamps = Array.from(new Set([...arr1.map((item) => item.timeStamp), ...arr2.map((item) => item.timeStamp)])).sort((a, b) => a - b); // 时间戳为数字时排序，字符串格式需调整排序逻辑

  // 步骤 2：定义补全单个数组的函数
  const completeArray = (arr) => {
    return allTimeStamps.map((targetTs) => {
      // 查找当前时间戳在原数组中的对象
      const foundItem = arr.find((item) => item.timeStamp === targetTs);
      if (foundItem) {
        // 存在则返回原对象（保留所有字段）
        return { ...foundItem };
      } else {
        // 不存在则补全：timeStamp 为目标值，value 为 null，其他字段可选补 null
        return {
          timeStamp: targetTs,
          [valueKey]: null,
          // 若有其他固定字段，可在此补充（如：name: null, type: null）
        };
      }
    });
  };
  const alignedArr1 = completeArray(arr1);
  const alignedArr2 = completeArray(arr2);

  return [alignedArr1, alignedArr2];
}

const SlowSql: React.FC<SlowSqlProps> = ({ filter, onChange }) => {
  const params: any = getParamsFromUrl();
  const [selectedDatabase, setSelectedDatabase] = useState<string>('');
  const [selectedSqlTemplate, setSelectedSqlTemplate] = useState<string>(params.sqlTemplate || '');
  const [minDuration, setMinDuration] = useState<number | undefined>(100);
  const [maxDuration, setMaxDuration] = useState<number | undefined>(undefined);
  const [databaseList, setDatabaseList] = useState<any[]>([]);
  const [templateList, setTemplateList] = useState([]);
  const [loading, setLoading] = useState(false);
  const [sqlStatsChartOptions, setSqlStatsChartOptions] = useState({});
  const [durationChartOptions, setdurationChartOptions] = useState({});
  const [sqlList, setSqlList] = useState([]);
  const hasMore = useRef(false);
  const [hasLoad, setHasLoad] = useState(false);
  const after = useRef('');
  // 侧边栏状态管理
  const [sidebarVisible, setSidebarVisible] = useState(false);
  const [selectedRecord, setSelectedRecord] = useState<any>(null);
  const serviceChange = useRef(false);
  const prevServiceName = useRef(filter.service_name);

  // 表格列定义
  const columns = [
    {
      title: '数据库',
      dataIndex: 'dbInstance',
      key: 'dbInstance',
      width: 120,
      render(text, record) {
        return (
          <div>
            {record.dbInstanceUrl ? (
              <a
                onClick={() => {
                  if (record.dbInstanceUrl) {
                    window.open(record.dbInstanceUrl);
                  }
                }}
              >
                {text}
              </a>
            ) : (
              <div>{text}</div>
            )}

            <div>
              {record?.dbAddress}/{record?.dbName}
            </div>
          </div>
        );
      },
    },
    {
      title: 'SQL模板',
      dataIndex: 'sqlTemplate',
      key: 'sqlTemplate',
      render(text) {
        return <span style={{ wordBreak: 'break-word' }}>{text}</span>;
      },
    },
    {
      title: '最大耗时(ms)',
      dataIndex: 'maxDuration',
      key: 'maxDuration',
      width: 120,
    },
    {
      title: '平均耗时(ms)',
      dataIndex: 'avgDuration',
      key: 'avgDuration',
      width: 120,
    },
    {
      title: '最小耗时(ms)',
      dataIndex: 'minDuration',
      key: 'minDuration',
      width: 120,
    },
    {
      title: '执行次数',
      dataIndex: 'sqlCount',
      key: 'sqlCount',
      width: 100,
    },
    {
      title: '操作',
      key: 'action',
      render: (record: any) => (
        <div>
          <Button type='link' icon={<EyeOutlined />} onClick={() => handleOptimize(record)}>
            明细查看
          </Button>
        </div>
      ),
    },
  ];

  const handleOptimize = (record: any) => {
    setSelectedRecord(record);
    setSidebarVisible(true);
  };

  // 使用useCallback包装getSlowSqlList函数，确保能访问最新状态
  const getSlowSqlList = useCallback(() => {
    setLoading(true);
    const [start, end] = getTimeRange(filter.range);
    getSlowSqlListApi({
      serviceName: filter.service_name,
      startTime: start,
      endTime: end,
      namespace: filter.namespace,
      sqlTemplate: selectedSqlTemplate,
      dbConnectString: selectedDatabase,
      minDuration: minDuration,
      maxDuration: maxDuration,
      after: after.current,
    }).then((res) => {
      setLoading(false);
      if (after.current) {
        setSqlList((old) => old.concat(res.dat.slowSqlPageList));
      } else {
        setSqlList(res.dat.slowSqlPageList);
      }
      if (res.dat.after) {
        after.current = res.dat.after;
        hasMore.current = true;
        setHasLoad(false);
      } else {
        hasMore.current = false;
        setHasLoad(true);
      }
    });
  }, [filter, selectedSqlTemplate, selectedDatabase, minDuration, maxDuration]);

  // 获取数据库列表
  useEffect(() => {
    const fetchDatabases = async () => {
      getDataBaseList({ serviceName: filter.service_name, namespace: filter.namespace }).then((res) => {
        const data = res.dat;
        setDatabaseList(
          data?.map((item) => {
            return {
              label: item.displayName,
              value: item.displayName,
            };
          }),
        );
      });
    };

    if (filter.service_name && filter.namespace) {
      fetchDatabases();
    }
  }, [filter.service_name, filter.namespace]);

  useEffect(() => {
    if (!filter.service_name) {
      return;
    }
    const [start, end] = getTimeRange(filter.range);
    getSqlTemplateList({ serviceName: filter.service_name, namespace: filter.namespace, startTime: start, endTime: end }).then((res) => {
      const data = res.dat;
      setTemplateList(
        data?.map((item) => {
          return {
            label: item,
            value: item,
          };
        }),
      );
    });
  }, [filter]);

  useEffect(() => {
    if (!filter.service_name) {
      return;
    }
    if (!prevServiceName.current) {
      prevServiceName.current = filter.service_name;
      return;
    }
    if (prevServiceName.current === filter.service_name) {
      return;
    }
    if (!selectedSqlTemplate && !selectedDatabase) {
      prevServiceName.current = filter.service_name;
      return;
    }
    serviceChange.current = true;
    setSelectedDatabase('');
    setSelectedSqlTemplate('');
    prevServiceName.current = filter.service_name;
  }, [filter.service_name]);

  useEffect(() => {
    if (!filter.service_name) {
      return;
    }
    if (serviceChange.current) {
      serviceChange.current = false;
      return;
    }
    after.current = '';
    const [start, end] = getTimeRange(filter.range);
    getExecuteCount({
      serviceName: filter.service_name,
      startTime: start,
      endTime: end,
      namespace: filter.namespace,
      sqlTemplate: selectedSqlTemplate,
      dbConnectString: selectedDatabase,
      minDuration: minDuration,
      maxDuration: maxDuration,
    }).then((res) => {
      let { cpuRate, executeCount } = res.dat;
      const [arr1, arr2] = alignArraysByTimeStamp(executeCount || [], cpuRate || [], 'sqlCount');
      const timeArr = arr1.map((item) => moment(item.timeStamp));
      const categories = timeArr.map((item) => item.format('HH:mm'));
      const data1 = arr1.map((item) => item.sqlCount);
      const data2 = arr2.map((item) => item.sqlCount);
      console.log('categories', categories, data1, data2);
      // SQL统计图配置
      const sqlStatsChart = {
        chart: {
          type: 'column',
          height: 300,
          backgroundColor: '#f9f9f9',
        },
        title: {
          text: 'SQL执行统计', // 标题文本
          align: 'left', // 左对齐
          margin: 30, // 标题与图表主体的间距
          y: 16, // 垂直偏移量（单位px）
          style: {
            // 字体样式
            fontSize: '16px', // 字体大小
            fontWeight: 'bold',
            color: '#333',
          },
        },
        xAxis: {
          type: 'datetime',
          categories: categories,
        },
        yAxis: [
          {
            title: {
              text: '慢SQL次数',
            },
          },
          {
            title: {
              text: 'CPU利用率 (%)',
            },
            opposite: true,
          },
        ],
        series: [
          {
            name: '慢SQL次数',
            type: 'column',
            data: data1,
            yAxis: 0,
          },
          {
            name: 'CPU利用率',
            type: 'spline',
            data: data2,
            yAxis: 1,
            marker: {
              enabled: false,
            },
            connectNulls: true, // 添加这行来连接null值的数据点
          },
        ],
        tooltip: {
          shared: true, // 共享tooltip，同时显示两个系列数据
          formatter: function () {
            const that: any = this;
            // 通过x轴索引获取原始时间戳，格式化为HH:mm:ss
            let time = timeArr[that.x].format('HH:mm:ss');

            // 拼接tooltip内容
            let tooltipContent = `<b>时间：${time}</b><br/>`;

            // 遍历两个系列，分别显示（缺失值显示为“-”）
            that.points.forEach((point) => {
              const value = point.y !== null ? point.y : '-';
              let unit = '';
              if (point.series.name === '慢SQL次数') {
                unit = ' 次';
              } else if (point.series.name === 'CPU利用率') {
                unit = ' %';
              }
              tooltipContent += `<span style="color: ${point.series.color}">●</span> ` + `${point.series.name}：<b>${value}${unit}</b><br/>`;
            });

            return tooltipContent;
          },
          padding: 10,
          lineWidth: 0,
        },
        credits: {
          enabled: false,
        },
      };
      setSqlStatsChartOptions(sqlStatsChart);
    });
    getExecuteCost({
      serviceName: filter.service_name,
      startTime: start,
      endTime: end,
      namespace: filter.namespace,
      sqlTemplate: selectedSqlTemplate,
      dbConnectString: selectedDatabase,
      minDuration: minDuration,
      maxDuration: maxDuration,
    }).then((res) => {
      const data = res.dat;
      // 分段耗时SQL分布图配置
      const durationChartOptions = {
        chart: {
          type: 'bar',
          height: 300,
          backgroundColor: '#f9f9f9',
        },
        title: {
          text: 'SQL耗时分布', // 标题文本
          align: 'left', // 左对齐
          margin: 30, // 标题与图表主体的间距
          y: 16, // 垂直偏移量（单位px）
          style: {
            // 字体样式
            fontSize: '16px', // 字体大小
            fontWeight: 'bold',
            color: '#333',
          },
        },
        xAxis: {
          categories: data.map((item) => item.key),
          title: {
            text: '耗时区间',
          },
        },
        yAxis: {
          min: 0,
          title: false,
          minRange: 1,
        },
        plotOptions: {
          bar: {
            dataLabels: {
              enabled: true,
            },
          },
        },
        series: [
          {
            name: 'SQL耗时(次数)',
            data: data.map((item) => item.count),
            tooltip: {
              valueSuffix: ' 次',
            },
          },
        ],
        credits: {
          enabled: false,
        },
      };
      setdurationChartOptions(durationChartOptions);
    });
    getSlowSqlList();
  }, [filter, selectedDatabase, selectedSqlTemplate, minDuration, maxDuration]);

  const loadMore = useCallback(
    debounce((e) => {
      const { scrollHeight, scrollTop, clientHeight } = e.target;
      if (scrollHeight - scrollTop - clientHeight <= 10 && hasMore.current) {
        console.log('滑动到底部');
        getSlowSqlList();
      }
    }, 300),
    [getSlowSqlList],
  );

  useEffect(() => {
    const grafana = document.querySelector('.slowSqlContent');
    console.log('grafana', grafana);
    grafana?.addEventListener('scroll', loadMore);
    return () => {
      grafana?.removeEventListener('scroll', loadMore);
    };
  }, [loadMore]);

  useEffect(() => {
    console.log('params.sqlTemplate', params.sqlTemplate);
    if (params.sqlTemplate) {
      setSelectedSqlTemplate(params.sqlTemplate);
    }
  }, []);

  return (
    <div className={styles.slowSqlContainer}>
      {/* 筛选区域 */}
      <div className={styles.filterCard}>
        <Space size='large'>
          <div>
            <span>数据库：</span>
            <Select
              showSearch
              value={selectedDatabase}
              onChange={setSelectedDatabase}
              placeholder='请选择数据库'
              style={{ width: 200 }}
              dropdownMatchSelectWidth={false}
              allowClear
              loading={loading}
              options={databaseList}
            ></Select>
          </div>

          <div>
            <span>SQL模板：</span>
            <Select
              showSearch
              value={selectedSqlTemplate}
              onChange={(val) => {
                console.log(val || '');
                setSelectedSqlTemplate(val || '');
              }}
              options={templateList}
              dropdownMatchSelectWidth={700}
              placeholder='请选择SQL模板'
              style={{ width: 200 }}
              allowClear
            ></Select>
          </div>

          <div>
            <span>耗时范围(ms)：</span>
            <Space>
              <Input
                type='number'
                placeholder='最小耗时'
                defaultValue={minDuration}
                onBlur={(e) => {
                  setMinDuration(e.target.value ? Number(e.target.value) : undefined);
                }}
                style={{ width: 100 }}
              />
              <span>-</span>
              <Input
                type='number'
                placeholder='最大耗时'
                onBlur={(e) => {
                  setMaxDuration(e.target.value ? Number(e.target.value) : undefined);
                }}
                style={{ width: 100 }}
              />
            </Space>
          </div>
        </Space>
      </div>

      <div className={`${styles.content} slowSqlContent`}>
        {/* 图表区域 */}
        <Row gutter={16} className={styles.chartRow}>
          <Col span={12}>
            <div className={styles.card}>
              <HighchartsReact highcharts={Highcharts} options={sqlStatsChartOptions} />
            </div>
          </Col>
          <Col span={12}>
            <div className={styles.card}>
              <HighchartsReact highcharts={Highcharts} options={durationChartOptions} />
            </div>
          </Col>
        </Row>

        {/* 表格区域 */}
        <Table columns={columns} dataSource={sqlList} rowKey='id' loading={loading} pagination={false} className={styles.table} />

        {hasLoad && (
          <Divider dashed plain>
            数据加载完成
          </Divider>
        )}
      </div>

      {/* 侧边栏Drawer */}
      <SidebarDrawer
        visible={sidebarVisible}
        filter={filter}
        onClose={() => setSidebarVisible(false)}
        selectedRecord={selectedRecord}
        minDuration={minDuration}
        maxDuration={maxDuration}
      />
    </div>
  );
};

export default SlowSql;
