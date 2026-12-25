/*
 * Copyright 2022 Nightingale Team
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */
import React, { useState, useEffect, useContext, useRef } from 'react';
import moment from 'moment';
import _, { set } from 'lodash';
import { Space, InputNumber, Radio, Button, Popover, Spin } from 'antd';
import { LineChartOutlined, AreaChartOutlined, SettingOutlined, ShareAltOutlined } from '@ant-design/icons';
import TimeRangePicker, { IRawTimeRange, parseRange } from '@/components/TimeRangePicker';
import LineGraphStandardOptions from './components/GraphStandardOptions';
import Timeseries from '@/pages/dashboard/Renderer/Renderer/Timeseries';
import Timeseries2 from '@/pages/dashboard/Renderer/Renderer/Timeseries2';
import { completeBreakpoints } from '@/pages/dashboard/Renderer/datasource/utils';
import { CommonStateContext } from '@/App';
import { getPromData, setTmpChartData } from './services';
import { QueryStats } from './components/QueryStatsView';

interface IProps {
  url: string;
  datasourceValue: number;
  promql?: string;
  setQueryStats: (stats: QueryStats) => void;
  setErrorContent: (content: string) => void;
  contentMaxHeight: number;
  range: IRawTimeRange;
  setRange: (range: IRawTimeRange) => void;
  step?: number;
  setStep?: (step?: number) => void;
  graphOperates: {
    enabled: boolean;
  };
  refreshFlag?: string;
  showControl?: boolean;
  plotLines?: any[];
  unit?: string;
  marker?: any;
  plotBands?: any;
  showTable?: boolean;
  title?: string;
  service_name?: string;
  eventBeginTime?: number;
  events?: any[];
}

enum ChartType {
  Line = 'line',
  StackArea = 'stackArea',
}

const getSerieName = (metric: any) => {
  const metricName = metric?.__name__ || '';
  const labels = _.keys(metric)
    .filter((ml) => ml !== '__name__')
    .map((label) => {
      return `${label}="${metric[label]}"`;
    });
  console.log('metric', metric, _.join(labels, ','));
  return `${metricName}{${_.join(labels, ',')}}`;
};

export default function Graph(props: IProps) {
  const { datasourceList } = useContext(CommonStateContext);
  const {
    url,
    datasourceValue,
    promql,
    setQueryStats,
    setErrorContent,
    contentMaxHeight,
    range,
    setRange,
    step,
    setStep,
    graphOperates,
    refreshFlag,
    showControl = true,
    plotLines,
    unit,
    marker,
    plotBands,
    showTable = true,
    title,
    service_name,
    eventBeginTime,
    events,
  } = props;
  const [data, setData] = useState<any[]>([]);
  const [highLevelConfig, setHighLevelConfig] = useState({
    shared: true,
    sharedSortDirection: 'desc',
    legend: true,
    unit: undefined,
    reverseColorOrder: false,
    colorDomainAuto: true,
    colorDomain: [],
    chartheight: 300,
  });
  const [chartType, setChartType] = useState<ChartType>(ChartType.Line);
  const [step2, setStep2] = useState(step);
  const step2Ref = useRef(step);
  const [loading, setLoading] = useState(false);
  const [time, setTime] = useState<any>({});

  console.log('events', events);

  const lineGraphProps = {
    custom: {
      drawStyle: 'lines',
      fillOpacity: chartType === ChartType.Line ? 0 : 0.5,
      stack: chartType === ChartType.Line ? 'hidden' : 'noraml',
      lineInterpolation: 'smooth',
    },
    options: {
      legend: {
        displayMode: highLevelConfig.legend ? 'table' : 'hidden',
      },
      tooltip: {
        mode: highLevelConfig.shared ? 'all' : 'single',
        sort: highLevelConfig.sharedSortDirection,
      },
      standardOptions: {
        util: highLevelConfig.unit,
      },
    },
  };

  useEffect(() => {
    setStep2(step);
    step2Ref.current = step;
  }, [step]);

  useEffect(() => {
    console.log('datasourceValue', datasourceValue, promql);
    if (datasourceValue && promql) {
      const parsedRange = parseRange(range);
      const start = moment(parsedRange.start).unix();
      const end = moment(parsedRange.end).unix();
      setTime({ start, end });
      let realStep = step2Ref.current;
      if (!realStep) {
        realStep = Math.max(Math.floor((end - start) / 240), 1);
        setStep2(realStep);
        step2Ref.current = realStep;
      }
      const queryStart = Date.now();
      setLoading(true);
      getPromData(`${url}/${datasourceValue}/api/v1/query_range`, {
        query: promql,
        start: start,
        end: end,
        step: realStep,
      })
        .then((res) => {
          const series = _.map(res?.result, (item) => {
            item.values = item.values?.map((e) => {
              if (e[1]) {
                e[1] = Number(e[1]);
              }
              return e;
            });
            if (!item.metric?.service_name && service_name) {
              item.metric.service_name = service_name;
            }
            return {
              id: _.uniqueId('series_'),
              name: getSerieName(item.metric),
              metric: item.metric,
              data: completeBreakpoints(realStep, item.values),
            };
          });
          setQueryStats({
            loadTime: Date.now() - queryStart,
            resolution: step,
            resultSeries: series.length,
          });

          console.log('series', series);

          setData(series);
          setLoading(false);
        })
        .catch((err) => {
          const msg = _.get(err, 'message');
          setErrorContent(`Error executing query: ${msg}`);
          setLoading(false);
        });
    }
  }, [JSON.stringify(range), datasourceValue, promql, refreshFlag]);

  return (
    <Spin spinning={loading}>
      <div className='prom-graph-graph-container'>
        {showControl && (
          <div className='prom-graph-graph-controls'>
            <Space>
              <TimeRangePicker value={range} onChange={setRange} dateFormat='YYYY-MM-DD HH:mm:ss' />
              <div>
                <span className='ml-[6px]'>步长：</span>
                <InputNumber
                  placeholder='步长'
                  value={step2}
                  onKeyDown={(e: any) => {
                    if (e.code === 'Enter') {
                      const val = _.toNumber(e.target.value);
                      setStep2(val);
                      step2Ref.current = val;
                    }
                  }}
                  onBlur={(e) => {
                    const val = _.toNumber(e.target.value);
                    setStep2(val);
                    step2Ref.current = val;
                  }}
                />
              </div>

              {/* <Radio.Group
              options={[
                { label: <LineChartOutlined />, value: ChartType.Line },
                { label: <AreaChartOutlined />, value: ChartType.StackArea },
              ]}
              onChange={(e) => {
                e.preventDefault();
                setChartType(e.target.value);
              }}
              value={chartType}
              optionType='button'
              buttonStyle='solid'
            />
            {graphOperates.enabled && (
              <>
                <Popover
                  placement='left'
                  content={<LineGraphStandardOptions highLevelConfig={highLevelConfig} setHighLevelConfig={setHighLevelConfig} />}
                  trigger='click'
                  autoAdjustOverflow={false}
                  getPopupContainer={() => document.body}
                >
                  <Button icon={<SettingOutlined />} />
                </Popover>
                <Button
                  icon={
                    <ShareAltOutlined
                      onClick={() => {
                        const dataProps = {
                          type: 'timeseries',
                          version: '3.0.0',
                          name: promql,
                          step,
                          range,
                          ...lineGraphProps,
                          targets: [
                            {
                              expr: promql,
                            },
                          ],
                          datasourceCate: 'prometheus',
                          datasourceName: _.find(datasourceList, { id: datasourceValue })?.name,
                          datasourceValue,
                        };
                        setTmpChartData([
                          {
                            configs: JSON.stringify({
                              dataProps,
                            }),
                          },
                        ]).then((res) => {
                          const ids = res.dat;
                          window.open('/chart/' + ids);
                        });
                      }}
                    />
                  }
                />
              </>
            )} */}
            </Space>
          </div>
        )}

        {/* <Timeseries inDashboard={false} values={lineGraphProps as any} series={data} /> */}
        <Timeseries2
          inDashboard={false}
          chartHeight='300px'
          values={lineGraphProps as any}
          series={data}
          time={time}
          plotLines={plotLines}
          unit={unit}
          marker={marker}
          plotBands={plotBands}
          showTable={showTable}
          title={title}
          eventBeginTime={eventBeginTime}
          events={events}
        />
      </div>
    </Spin>
  );
}
