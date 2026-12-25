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
import { Dropdown, Menu, Modal } from 'antd';
import { CopyOutlined, ExpandOutlined, CompressOutlined, MoreOutlined } from '@ant-design/icons';
import { copy2ClipBoard } from '@/utils';
import { TNil } from '../../../type';
import { KeyValuePair, Link } from '../../../type';

import './KeyValuesTable.css';

const jsonObjectOrArrayStartRegex = /^(\[|\{)/;

function tryParseJson(value: string) {
  // if the value is a string representing actual json object or array, then use json-markup
  // otherwise just return as is
  try {
    return jsonObjectOrArrayStartRegex.test(value) ? JSON.parse(value) : value;
  } catch (_) {
    return value;
  }
}

const stringMarkup = (value: string) => (
  <div className='json-markup'>
    <span className='json-markup-string' style={{ whiteSpace: 'pre' }}>
      {value}
    </span>
  </div>
);

function _jsonMarkup(value: any) {
  return <pre className='json-markup'>{JSON.stringify(value, null, 2)}</pre>;
}

function formatValue(value: any) {
  let content;

  if (typeof value === 'string') {
    const parsed = tryParseJson(value);
    content = typeof parsed === 'string' ? stringMarkup(parsed) : _jsonMarkup(parsed);
  } else {
    content = _jsonMarkup(value);
  }

  return <div className='ub-inline-block'>{content}</div>;
}

export const LinkValue = (props: { href: string; title?: string; children: React.ReactNode }) => (
  <a href={props.href} title={props.title} target='_blank' rel='noopener noreferrer'>
    {props.children}
  </a>
);

LinkValue.defaultProps = {
  title: '',
};

const linkValueList = (links: Link[]) => (
  <Menu>
    {links.map(({ text, url }, index) => (
      // `index` is necessary in the key because url can repeat
      // eslint-disable-next-line react/no-array-index-key
      <Menu.Item key={`${url}-${index}`}>
        <LinkValue href={url}>{text}</LinkValue>
      </Menu.Item>
    ))}
  </Menu>
);

type KeyValuesTableProps = {
  data: KeyValuePair[];
  linksGetter: ((pairs: KeyValuePair[], index: number) => Link[]) | TNil;
};

const COLLAPSED_MAX_HEIGHT = 200;

export default function KeyValuesTable(props: KeyValuesTableProps) {
  const { data, linksGetter } = props;
  const [tallRows, setTallRows] = React.useState<Set<number>>(new Set());
  const [modalIndex, setModalIndex] = React.useState<number | null>(null);
  const valueRefs = React.useRef<Map<number, HTMLDivElement>>(new Map());

  // 测量每行 value 的实际高度，超过阈值则标记为 tallRow
  React.useLayoutEffect(() => {
    const tall = new Set<number>();
    valueRefs.current.forEach((el, index) => {
      if (el && el.scrollHeight > COLLAPSED_MAX_HEIGHT) {
        tall.add(index);
      }
    });
    setTallRows(tall);
  }, [data]);

  return (
    <div className='KeyValueTable u-simple-scrollbars'>
      <table className='u-width-100'>
        <tbody className='KeyValueTable--body'>
          {data.map((row, i) => {
            const jsonTable = formatValue(row.value);
            const links = linksGetter ? linksGetter(data, i) : null;
            const isTall = tallRows.has(i);
            const valueMarkup = (
              <div>
                <div
                  ref={(el) => {
                    if (el) {
                      valueRefs.current.set(i, el);
                    }
                  }}
                  className={!isTall ? 'KeyValueTable--valueExpanded' : 'KeyValueTable--valueCollapsed'}
                >
                  {jsonTable}
                </div>
                {isTall && (
                  <button
                    type='button'
                    className='KeyValueTable--toggleBtn'
                    onClick={() => setModalIndex(i)}
                    style={{
                      display: 'block',
                      marginTop: 6,
                      color: '#0052d9',
                      cursor: 'pointer',
                      background: 'none',
                      border: 'none',
                      padding: 0,
                      fontSize: 12,
                    }}
                  >
                    更多
                  </button>
                )}
              </div>
            );
            const menu = (
              <Menu>
                <Menu.Item key='copy' onClick={() => copy2ClipBoard(row.value)}>
                  <CopyOutlined style={{ marginRight: 8 }} />
                  复制值
                </Menu.Item>
                <Menu.Item key='copyAll' onClick={() => copy2ClipBoard(JSON.stringify(row, null, 2))}>
                  <CopyOutlined style={{ marginRight: 8 }} />
                  复制键值对
                </Menu.Item>
              </Menu>
            );
            return (
              // `i` is necessary in the key because row.key can repeat
              // eslint-disable-next-line react/no-array-index-key
              <tr className='KeyValueTable--row' key={`${row.key}-${i}`}>
                <td className='KeyValueTable--keyColumn break-words break-all whitespace-normal'>{row.key}</td>
                <td className='KeyValueTable--valueColumn'>{valueMarkup}</td>
                <td className='KeyValueTable--copyColumn'>
                  <Dropdown overlay={menu} trigger={['click']}>
                    <MoreOutlined style={{ cursor: 'pointer', fontSize: 16, color: '#999' }} />
                  </Dropdown>
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
      <Modal
        visible={modalIndex !== null}
        title={modalIndex !== null ? data[modalIndex].key : undefined}
        footer={null}
        onCancel={() => setModalIndex(null)}
        width={800}
        bodyStyle={{ maxHeight: '70vh', overflowY: 'auto' }}
      >
        {modalIndex !== null ? formatValue(data[modalIndex].value) : null}
      </Modal>
    </div>
  );
}
