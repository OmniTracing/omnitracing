// Copyright (c) 2017 Uber Technologies, Inc.
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
// http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.

import * as React from 'react';
import cx from 'classnames';
import _sortBy from 'lodash/sortBy';
import { DownOutlined, RightOutlined } from '@ant-design/icons';
import AccordianKeyValues from './AccordianKeyValues';
import { formatDuration } from '../../../utils/date';
import { TNil } from '../../../type';
import { Log, KeyValuePair, Link } from '../../../type';
import './AccordianLogs.css';

type AccordianLogsProps = {
  interactive?: boolean;
  isOpen: boolean;
  linksGetter: ((pairs: KeyValuePair[], index: number) => Link[]) | TNil;
  logs: Log[];
  onItemToggle?: (log: Log) => void;
  onToggle?: () => void;
  openedItems?: Set<Log>;
  timestamp: number;
};

export default function AccordianLogs(props: AccordianLogsProps) {
  const { interactive, linksGetter, logs, timestamp } = props;
  // 使用 closedKeys 存储已关闭的项，默认全部展开（因为初始为空）
  const [closedKeys, setClosedKeys] = React.useState<Set<string>>(new Set());

  // 当 logs 变化时，重置 closedKeys（即全部展开）
  // 添加 logs.length 以防 logs 是 mutable 更新
  React.useEffect(() => {
    setClosedKeys(new Set());
  }, [logs, logs.length]);

  const handleToggle = (key: string) => {
    const newClosed = new Set(closedKeys);
    if (newClosed.has(key)) {
      newClosed.delete(key);
    } else {
      newClosed.add(key);
    }
    setClosedKeys(newClosed);
  };

  return (
    <div className='AccordianLogs'>
      <div className='AccordianLogs--content'>
        {_sortBy(logs, 'timestamp').map((log, i) => {
          const eventField = log.fields.find((f) => f.key === 'event');
          const eventValue = eventField ? eventField.value : 'Log';
          const key = `${log.timestamp}-${i}`;
          const isOpen = !closedKeys.has(key);
          return (
            <AccordianKeyValues
              // `i` is necessary in the key because timestamps can repeat
              // eslint-disable-next-line react/no-array-index-key
              key={key}
              className={cx('AccordianKeyValues--log', i < logs.length - 1 ? 'ub-mb1' : null)}
              data={log.fields || []}
              highContrast
              interactive={interactive}
              isOpen={isOpen}
              label={
                <div>
                  <div className='ub-bold'>{eventValue}</div>
                  <div style={{ fontSize: '12px', color: '#999', fontWeight: 'normal' }}>{formatDuration(log.timestamp - timestamp)}</div>
                </div>
              }
              linksGetter={linksGetter}
              onToggle={interactive ? () => handleToggle(key) : null}
            />
          );
        })}
      </div>
    </div>
  );
}

AccordianLogs.defaultProps = {
  interactive: true,
  linksGetter: undefined,
  onItemToggle: undefined,
  onToggle: undefined,
  openedItems: undefined,
};
