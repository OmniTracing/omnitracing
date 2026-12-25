# Phase 5: 数据直方图 - 拖选和撤销功能

## 任务概述

**目标**: 实现基于 Highcharts 的日志数据直方图，支持拖动选择时间区间、撤销操作等交互功能。

**预估工时**: 2-3 天

**优先级**: P1（重要）

**依赖**: Phase 2 完成

---

## 1. 功能需求

### 1.1 控制条

位于内容区顶部，包含以下功能：

```
┌────────────────────────────────────────────────────────────┐
│ [▼] 共 1,234 条  |  排序: [最新▼]  |  [下载]  |  [其他]   │
└────────────────────────────────────────────────────────────┘
```

**功能点**:
1. **直方图开关**: 点击箭头收起/展开直方图
2. **数据量显示**: 显示当前查询结果总数
3. **排序控制**: 
   - 最新优先 (backward)
   - 最旧优先 (forward)
4. **下载按钮**: 导出日志为 JSON 或 CSV（可选）
5. **其他功能**: 预留扩展位置

### 1.2 数据直方图

**布局和交互**:

```
┌──────────────────────────────────────────────────────────┐
│  数据量                                                  │
│  1000 ┤   ┌─┐                                           │
│   800 ┤   │ │  ┌─┐                                      │
│   600 ┤ ┌─┤ ├──┤ ├──┐                                   │
│   400 ┤ │ │ │  │ │  │  ┌─┐                             │
│   200 ┤ │ │ │  │ │  │  │ │                             │
│     0 └─┴─┴─┴──┴─┴──┴──┴─┴─────────────────────────────┤
│       10:00  10:15  10:30  10:45  11:00                │
└──────────────────────────────────────────────────────────┘
         ↑───────拖动选择区间───────↑
```

**功能点**:
1. **柱状图展示**: 
   - 按分钟聚合日志数量
   - 使用全局时间步长查询
   - 柱子颜色与日志级别对应（可选）

2. **拖动选择时间区间**:
   - 鼠标拖动选择连续的柱子
   - 选中区域高亮显示
   - 松开鼠标后更新全局时间区间
   - 触发日志列表重新查询

3. **撤销功能**:
   - 记录每次拖选产生的时间区间变更
   - 显示"撤销"按钮（直方图左上角）
   - 点击撤销回到上一个时间区间
   - 最多撤销到初始时间区间
   - 外部手动修改时间后，清空撤销历史

4. **空状态处理**:
   - 数据为空时显示提示
   - 查询失败时显示错误信息

### 1.3 参考实现

**位置**: APM看板 - 自定义监控 - 限流请求数柱状图

**文件路径**（待确认）:
- `src/pages/grafana/components/CustomMonitoring/...`

**可复用的逻辑**:
- 拖选时间区间的实现
- 撤销历史管理
- Highcharts 配置

---

## 2. 技术设计

### 2.1 控制条组件

**文件**: `src/pages/log/components/ContentArea/ControlBar.tsx`

```typescript
import React from 'react';
import { Space, Button, Select, Tooltip } from 'antd';
import { DownOutlined, UpOutlined, DownloadOutlined } from '@ant-design/icons';
import styles from './ControlBar.module.less';

interface ControlBarProps {
  total: number;
  direction: 'forward' | 'backward';
  onDirectionChange: (direction: 'forward' | 'backward') => void;
  histogramVisible: boolean;
  onHistogramToggle: () => void;
  onDownload?: () => void;
}

const ControlBar: React.FC<ControlBarProps> = ({
  total,
  direction,
  onDirectionChange,
  histogramVisible,
  onHistogramToggle,
  onDownload,
}) => {
  return (
    <div className={styles.controlBar}>
      <Space>
        {/* 直方图开关 */}
        <Button
          size='small'
          icon={histogramVisible ? <UpOutlined /> : <DownOutlined />}
          onClick={onHistogramToggle}
        />

        {/* 数据量 */}
        <span className={styles.total}>共 {total.toLocaleString()} 条</span>

        {/* 排序 */}
        <span className={styles.label}>排序:</span>
        <Select
          size='small'
          value={direction}
          onChange={onDirectionChange}
          style={{ width: 120 }}
          options={[
            { label: '最新优先', value: 'backward' },
            { label: '最旧优先', value: 'forward' },
          ]}
        />

        {/* 下载 */}
        {onDownload && (
          <Tooltip title='导出日志'>
            <Button
              size='small'
              icon={<DownloadOutlined />}
              onClick={onDownload}
            >
              下载
            </Button>
          </Tooltip>
        )}
      </Space>
    </div>
  );
};

export default ControlBar;
```

### 2.2 数据直方图组件

**文件**: `src/pages/log/components/ContentArea/Histogram.tsx`

```typescript
import React, { useEffect, useRef, useState } from 'react';
import Highcharts from 'highcharts';
import HighchartsReact from 'highcharts-react-official';
import { Button, Empty, Spin } from 'antd';
import { UndoOutlined } from '@ant-design/icons';
import moment from 'moment';
import type { HistogramBucket } from '../../types';
import styles from './Histogram.module.less';

interface HistogramProps {
  data: HistogramBucket[];
  loading?: boolean;
  onRangeSelect: (start: number, end: number) => void;
  onUndo?: () => void;
  canUndo?: boolean;
}

const Histogram: React.FC<HistogramProps> = ({
  data,
  loading = false,
  onRangeSelect,
  onUndo,
  canUndo = false,
}) => {
  const chartRef = useRef<HighchartsReact.RefObject>(null);

  const chartOptions: Highcharts.Options = {
    chart: {
      type: 'column',
      height: 200,
      zoomType: 'x',
      backgroundColor: '#fafafa',
    },
    title: {
      text: '',
    },
    xAxis: {
      type: 'datetime',
      labels: {
        format: '{value:%H:%M}',
      },
    },
    yAxis: {
      title: {
        text: '日志数量',
      },
      min: 0,
    },
    plotOptions: {
      column: {
        pointPadding: 0,
        borderWidth: 0,
        groupPadding: 0,
        shadow: false,
      },
      series: {
        cursor: 'pointer',
        allowPointSelect: true,
        states: {
          select: {
            color: '#0052d9',
            borderColor: '#0052d9',
          },
        },
      },
    },
    series: [
      {
        name: '日志数量',
        type: 'column',
        data: data.map((bucket) => ({
          x: bucket.timestamp * 1000, // Highcharts 使用毫秒
          y: bucket.count,
        })),
        color: '#1890ff',
      },
    ],
    legend: {
      enabled: false,
    },
    credits: {
      enabled: false,
    },
    tooltip: {
      formatter: function () {
        return `
          <b>${moment(this.x).format('YYYY-MM-DD HH:mm:ss')}</b><br/>
          日志数量: <b>${this.y}</b>
        `;
      },
    },
  };

  // 拖选事件处理
  useEffect(() => {
    const chart = chartRef.current?.chart;
    if (!chart) return;

    // Highcharts 拖选事件
    Highcharts.addEvent(chart, 'selection', function (event: any) {
      if (event.xAxis) {
        const start = Math.floor(event.xAxis[0].min / 1000);
        const end = Math.ceil(event.xAxis[0].max / 1000);
        onRangeSelect(start, end);
        return false; // 阻止默认缩放行为
      }
    });
  }, [onRangeSelect]);

  if (loading) {
    return (
      <div className={styles.loading}>
        <Spin />
      </div>
    );
  }

  if (!data.length) {
    return (
      <div className={styles.empty}>
        <Empty description='暂无数据' image={Empty.PRESENTED_IMAGE_SIMPLE} />
      </div>
    );
  }

  return (
    <div className={styles.histogram}>
      {/* 撤销按钮 */}
      {canUndo && (
        <Button
          size='small'
          icon={<UndoOutlined />}
          onClick={onUndo}
          className={styles.undoBtn}
        >
          撤销
        </Button>
      )}

      {/* 图表 */}
      <HighchartsReact
        highcharts={Highcharts}
        options={chartOptions}
        ref={chartRef}
      />
    </div>
  );
};

export default Histogram;
```

### 2.3 撤销历史管理 Hook

**文件**: `src/pages/log/hooks/useHistogramUndo.ts`

```typescript
import { useState, useCallback, useEffect, useRef } from 'react';

interface TimeRange {
  start: number;
  end: number;
}

/**
 * 直方图撤销功能管理
 */
export const useHistogramUndo = (initialRange: TimeRange) => {
  const [history, setHistory] = useState<TimeRange[]>([initialRange]);
  const [currentIndex, setCurrentIndex] = useState(0);
  const externalChangeFlag = useRef(false);

  // 记录新的时间区间
  const pushRange = useCallback((range: TimeRange) => {
    setHistory((prev) => {
      // 移除当前索引之后的历史
      const newHistory = prev.slice(0, currentIndex + 1);
      // 添加新区间
      return [...newHistory, range];
    });
    setCurrentIndex((prev) => prev + 1);
  }, [currentIndex]);

  // 撤销到上一个区间
  const undo = useCallback((): TimeRange | null => {
    if (currentIndex <= 0) return null;
    
    const prevIndex = currentIndex - 1;
    setCurrentIndex(prevIndex);
    return history[prevIndex];
  }, [currentIndex, history]);

  // 是否可以撤销
  const canUndo = currentIndex > 0;

  // 获取当前区间
  const currentRange = history[currentIndex];

  // 外部时间变更时清空历史
  const resetHistory = useCallback((newRange: TimeRange) => {
    externalChangeFlag.current = true;
    setHistory([newRange]);
    setCurrentIndex(0);
  }, []);

  return {
    currentRange,
    pushRange,
    undo,
    canUndo,
    resetHistory,
  };
};
```

### 2.4 数据查询

**接口**: `src/services/log.ts` (追加)

```typescript
/**
 * 查询日志直方图数据
 */
export function getLogHistogram(params: {
  service_name: string;
  namespace: string;
  start: number;
  end: number;
  query: string;
  step?: number; // 时间步长（秒），默认60
}) {
  return request(`${LOG_API_PREFIX}/histogram`, {
    method: 'GET',
    params,
  }).then((res) => {
    return {
      success: res.success || true,
      data: {
        buckets: res.data?.buckets || [],
      },
      err: res.err,
    };
  });
}

// TODO: 需要补充接口定义
// 问题：
// 1. 接口地址是什么？
// 2. 返回的数据格式？
// 3. step 参数如何计算？
```

---

## 3. 集成到主组件

**文件**: `src/pages/log/index.tsx` (更新)

```typescript
const [histogramVisible, setHistogramVisible] = useState(true);
const [histogramData, setHistogramData] = useState<HistogramBucket[]>([]);
const [direction, setDirection] = useState<'forward' | 'backward'>('backward');

const { currentRange, pushRange, undo, canUndo, resetHistory } = useHistogramUndo({
  start: moment(filter.range.start).unix(),
  end: moment(filter.range.end).unix(),
});

// 查询直方图数据
const loadHistogram = useCallback(async () => {
  // TODO: 实现
}, [filter, query]);

// 拖选时间区间
const handleRangeSelect = useCallback((start: number, end: number) => {
  pushRange({ start, end });
  
  // 更新全局时间区间
  setCommonHeader({
    ...commonHeader,
    range: {
      start: moment.unix(start).format('YYYY-MM-DD HH:mm:ss'),
      end: moment.unix(end).format('YYYY-MM-DD HH:mm:ss'),
    },
  });
}, [pushRange, setCommonHeader]);

// 撤销操作
const handleUndo = useCallback(() => {
  const prevRange = undo();
  if (prevRange) {
    setCommonHeader({
      ...commonHeader,
      range: {
        start: moment.unix(prevRange.start).format('YYYY-MM-DD HH:mm:ss'),
        end: moment.unix(prevRange.end).format('YYYY-MM-DD HH:mm:ss'),
      },
    });
  }
}, [undo, setCommonHeader]);

// 监听外部时间变更
useEffect(() => {
  const newRange = {
    start: moment(filter.range.start).unix(),
    end: moment(filter.range.end).unix(),
  };
  
  // 判断是否是外部变更（非直方图拖选）
  if (/* 条件判断 */) {
    resetHistory(newRange);
  }
}, [filter.range]);
```

---

## 4. 接口定义

### 4.1 直方图数据接口

```typescript
/**
 * 查询日志趋势直方图数据
 * GET /api/observe-data/v1/api_server/log/hitstat
 */

// 请求参数 (Query String)
interface HitstatRequest {
  query: string;    // 查询语法，例如: {service.name="user-service"}
  start: string;    // 起始时间，Unix 时间戳（秒）
  end: string;      // 结束时间，Unix 时间戳（秒）
  field: string;    // 聚合维度字段，例如: "_stream"
  step: string;     // 步长，单位秒，例如: "60"
}

// 请求示例
GET /api/observe-data/v1/api_server/log/hitstat?query={service.name="user-service"}&start=1701936000&end=1701939600&field=_stream&step=60

// 响应格式
interface HitstatResponse {
  hits?: {
    fields: {
      _stream?: string;  // 聚合维度值
    };
    timestamps: string[];  // 时间轴数组
    values: number[];      // 对应的数据点数组
    total: number;         // 总数
  }[];
}

// 响应示例
{
  "hits": [
    {
      "fields": { "_stream": "{service.name=\"user-service\"}" },
      "timestamps": ["1701936000", "1701936060", "1701936120", "1701936180"],
      "values": [123, 456, 789, 234],
      "total": 1602
    }
  ]
}

// 数据转换示例
function transformHistogramData(response: HitstatResponse): HistogramBucket[] {
  const buckets: HistogramBucket[] = [];
  
  response.hits?.forEach(hit => {
    hit.timestamps.forEach((ts, index) => {
      const timestamp = parseInt(ts);
      const existingBucket = buckets.find(b => b.timestamp === timestamp);
      
      if (existingBucket) {
        existingBucket.count += hit.values[index];
      } else {
        buckets.push({
          timestamp,
          count: hit.values[index],
        });
      }
    });
  });
  
  return buckets.sort((a, b) => a.timestamp - b.timestamp);
}
```

### 4.2 Step 计算规则

```typescript
/**
 * 根据时间范围计算合适的 step
 * 目标：确保柱子数量在 50-100 之间
 */
function calculateStep(start: number, end: number): number {
  const duration = end - start; // 秒
  
  // 预设步长选项
  const stepOptions = [10, 30, 60, 300, 600, 1800, 3600];
  
  for (const step of stepOptions) {
    const bucketCount = duration / step;
    if (bucketCount <= 100) {
      return step;
    }
  }
  
  // 超大时间范围，使用 1 小时步长
  return 3600;
}
```

---

## 5. 开发任务拆解

### Task 5.1: 实现控制条组件 ✅
- [ ] 创建 ControlBar 组件
- [ ] 实现数据量显示
- [ ] 实现排序切换
- [ ] 实现直方图开关

### Task 5.2: 实现数据直方图组件 ✅
- [ ] 创建 Histogram 组件
- [ ] 配置 Highcharts 柱状图
- [ ] 实现拖选时间区间
- [ ] 测试拖选交互

### Task 5.3: 实现撤销功能 ✅
- [ ] 创建 useHistogramUndo hook
- [ ] 实现历史记录管理
- [ ] 实现撤销按钮
- [ ] 处理外部时间变更

### Task 5.4: 查询直方图数据 ✅
- [ ] 实现 getLogHistogram 接口
- [ ] 集成到主组件
- [ ] Mock 数据测试

### Task 5.5: 参考现有实现 ✅
- [ ] 查找自定义监控的柱状图实现
- [ ] 提取可复用逻辑
- [ ] 适配到日志模块

---

## 6. Mock 数据

**文件**: `src/pages/log/mock.ts` (追加)

```typescript
export const mockHistogramData: HistogramBucket[] = Array.from({ length: 60 }, (_, i) => ({
  timestamp: 1701936000 + i * 60,
  count: Math.floor(Math.random() * 1000) + 100,
}));

export const mockGetHistogram = (): Promise<any> => {
  return new Promise((resolve) => {
    setTimeout(() => {
      resolve({
        success: true,
        data: {
          buckets: mockHistogramData,
        },
      });
    }, 300);
  });
};
```

---

## 7. 验收标准

### 7.1 功能验收
- [ ] 控制条正常显示各功能按钮
- [ ] 直方图正常展示柱状数据
- [ ] 拖选时间区间正常工作
- [ ] 撤销按钮正常显示和工作
- [ ] 外部时间变更清空撤销历史
- [ ] 直方图可收起/展开

### 7.2 交互体验
- [ ] 拖选操作流畅
- [ ] 撤销操作响应快速
- [ ] 直方图动画自然

### 7.3 边界情况
- [ ] 数据为空时显示空状态
- [ ] 只有一个时间点时禁用撤销
- [ ] 撤销到初始状态时按钮禁用

---

## 8. 注意事项

### 8.1 Highcharts 配置
- ⚠️ **拖选事件**: 使用 `Highcharts.addEvent` 监听 selection 事件
- ⚠️ **时间格式**: Highcharts 使用毫秒，后端使用秒，需转换
- ⚠️ **性能**: 数据点过多时考虑聚合

### 8.2 撤销逻辑
- ⚠️ **历史清空时机**: 外部手动修改时间时清空
- ⚠️ **历史长度限制**: 考虑限制最大历史记录数（如 10 条）

### 8.3 参考实现
- 优先查找自定义监控的柱状图实现
- 复用拖选和撤销逻辑

---

## 9. 相关文档

- [Phase 2: 核心查询流程](./phase2-核心查询流程.md)
- [Phase 4: 增强日志列表](./phase4-增强日志列表.md)
- [Highcharts 拖选实现](./highcharts-selection.md) (待创建)

---

**文档创建时间**: 2025-12-08  
**最后更新时间**: 2025-12-08  
**责任人**: 待分配

