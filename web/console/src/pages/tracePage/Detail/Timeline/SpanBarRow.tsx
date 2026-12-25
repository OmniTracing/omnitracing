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
import moment from 'moment';
import { ExclamationCircleOutlined } from '@ant-design/icons';
import TimelineRow from './TimelineRow';
import { ViewedBoundsFunctionType } from '../../utils';
import { formatDuration } from '../../utils/date';
import SpanTreeOffset from './SpanTreeOffset';
import SpanBar from './SpanBar';
import Ticks from './Ticks';
import { TNil } from '../../type';
import { TraceSpan } from '../../type';
import './SpanBarRow.css';
import ClientIcon from '../../icon/client.svg';
import DbIcon from '../../icon/db.svg';
import DubboIcon from '../../icon/dubbo.svg';
import KafkaIcon from '../../icon/kafka.svg';
import RedisIcon from '../../icon/redis.svg';
import ServiceIcon from '../../icon/service.svg';
import LlmIcon from '../../icon/llm.svg';
import AgentIcon from '../../icon/agent.svg';
import ToolIcon from '../../icon/tool.svg';
import ApiIcon from '../../icon/api.svg';
import ClickIcon from '../../icon/click.svg';
import ResourceIcon from '../../icon/resource.svg';
import SessionIcon from '../../icon/session.svg';
import ViewIcon from '../../icon/view.svg';
import ErrorIcon from '../../icon/error.svg';

const START_TIME_COLUMN_WIDTH = 0.1;

type SpanBarRowProps = {
  className?: string;
  color: string;
  columnDivision: number;
  isChildrenExpanded: boolean;
  isDetailExpanded: boolean;
  isMatchingFilter: boolean;
  onDetailToggled: (spanID: string) => void;
  onChildrenToggled: (spanID: string) => void;
  numTicks: number;
  rpc?:
    | {
        viewStart: number;
        viewEnd: number;
        color: string;
        operationName: string;
        serviceName: string;
      }
    | TNil;
  noInstrumentedServer?:
    | {
        color: string;
        serviceName: string;
      }
    | TNil;
  showErrorIcon: boolean;
  getViewedBounds: ViewedBoundsFunctionType;
  traceStartTime: number;
  span: TraceSpan;
  focusSpan: (spanID: string) => void;
  traceType?: string;
  showStartTime?: boolean;
};

const getAiSpanIcon = (tags: any[]): any => {
  const kindTag = tags.find((tag) => tag.key === 'gen_ai.span.kind');
  if (!kindTag) return undefined;
  const kind = String(kindTag.value).toUpperCase();
  if (kind === 'LLM') return LlmIcon;
  if (kind === 'AGENT') return AgentIcon;
  if (kind === 'TOOL') return ToolIcon;
  return undefined;
};

/** 获取 gen_ai.operation.name 全大写，用于 LLM trace 展示 */
const getLlmOperationName = (tags: any[]): string | undefined => {
  const tag = tags.find((tag) => tag.key === 'gen_ai.operation.name');
  return tag ? String(tag.value).toUpperCase() : undefined;
};

/** 获取 LLM endpoint 名称：operation.name: agent.name，agent 缺失则取 request.model */
const getLlmEndpointName = (tags: any[]): string | undefined => {
  const opTag = tags.find((tag) => tag.key === 'gen_ai.operation.name');
  if (!opTag) return undefined;
  const agentTag =
    tags.find((tag) => tag.key === 'gen_ai.agent.name') ||
    tags.find((tag) => tag.key === 'gen_ai.request.model') ||
    tags.find((tag) => tag.key === 'gen_ai.tool.name');
  return agentTag ? `${opTag.value}: ${agentTag.value}` : opTag.value;
};

const getSpanIcon = (tags: any[]) => {
  const libraryTag = tags.find((tag) => tag.key === 'otel.library.name');
  const libraryName = libraryTag ? String(libraryTag.value).toLowerCase() : '';

  if (libraryName.includes('apache-dubbo')) {
    return DubboIcon;
  }
  if (libraryName.includes('jedis') || libraryName.includes('redisson') || libraryName.includes('lettuce')) {
    return RedisIcon;
  }
  if (libraryName.includes('kafka')) {
    return KafkaIcon;
  }
  if (libraryName.includes('jdbc')) {
    return DbIcon;
  }
  if (libraryName.includes('apache-httpclient') || libraryName.includes('apache-httpasyncclient') || libraryName.includes('http-url-connection')) {
    return ClientIcon;
  }
  if (libraryName === 'openapi' || libraryName.includes('io.opentelemetry.servlet') || libraryName.includes('spring')) {
    return ServiceIcon;
  }
  return ServiceIcon;
};

const getSpanKindLabel = (tags: any[]) => {
  const kindTag = tags.find((tag) => tag.key === 'span.kind');
  const kindValue = kindTag ? String(kindTag.value).toLowerCase() : '';

  if (kindValue === 'client') return '主';
  if (kindValue === 'server') return '被';
  if (kindValue === 'internal') return '内';
  if (kindValue === 'consumer') return '收';
  if (kindValue === 'producer') return '发';
  return null;
};

/** 前端日志类型 → { 图标, 中文标签 } 映射，基于 tags.type */
const FRONTEND_TYPE_MAP: Record<string, { icon: any; label: string }> = {
  pv: { icon: ViewIcon, label: '页面访问' },
  api: { icon: ApiIcon, label: '接口请求' },
  sdk_error: { icon: ServiceIcon, label: '异常错误' },
  session: { icon: SessionIcon, label: 'Session' },
  normal: { icon: ServiceIcon, label: '普通日志' },
  custom_time: { icon: ServiceIcon, label: '自定义测速' },
  custom_event: { icon: ServiceIcon, label: '自定义事件' },
  assets_speed: { icon: ResourceIcon, label: '静态资源' },
  page_performance: { icon: ServiceIcon, label: '页面性能' },
  web_vitals: { icon: ServiceIcon, label: 'Web Vitals' },
  sse: { icon: ServiceIcon, label: 'SSE 日志' },
};

/** severity（tags.level）→ 中文标签，参考 QueryBuilder 的 severity 定义 */
const FRONTEND_SEVERITY_LABEL_MAP: Record<string, string> = {
  INFO: 'info日志',
  ERROR: '通用错误',
  PROMISE_ERROR: 'Promise 错误',
  AJAX_ERROR: 'AJAX 请求错误',
  SCRIPT_ERROR: 'js加载错误',
  IMAGE_ERROR: '图片加载错误',
  CSS_ERROR: 'CSS 加载错误',
  MEDIA_ERROR: '媒体资源错误',
  WEBSOCKET_ERROR: 'WebSocket 错误',
  BLANK_SCREEN: '白屏',
  CUSTOM_ERROR: '自定义错误',
};

const getFrontendSpanTypeInfo = (tags: any[]) => {
  const typeTag = tags.find((tag) => tag.key === 'tags.type');
  if (!typeTag) return undefined;
  const type = String(typeTag.value).toLowerCase();

  // session 类型下进一步区分 view / action
  if (type === 'session') {
    const sessionTypeTag = tags.find((tag) => tag.key === 'tags.session_type');
    const sessionType = sessionTypeTag ? String(sessionTypeTag.value).toLowerCase() : '';
    if (sessionType === 'view') return { icon: ViewIcon, label: '页面浏览' };
    if (sessionType === 'action') return { icon: ClickIcon, label: '用户行为' };
    return { icon: SessionIcon, label: 'Session' };
  }

  const info = FRONTEND_TYPE_MAP[type];
  if (!info) return undefined;

  // normal 类型下，根据 severity（tags.level）进一步区分
  if (type === 'normal') {
    const levelTag = tags.find((tag) => tag.key === 'tags.level');
    const level = levelTag ? String(levelTag.value).toUpperCase() : '';
    const severityLabel = FRONTEND_SEVERITY_LABEL_MAP[level];
    if (severityLabel) {
      return { icon: info.icon, label: severityLabel };
    }
  }

  return info;
};

/** 参考 QueryBuilder 的 severity 定义，level ≠ INFO 即为错误 */
const isFrontendErrorLevel = (tags: any[]) => {
  const levelTag = tags.find((tag) => tag.key === 'tags.level');
  return levelTag && String(levelTag.value).toUpperCase() !== 'INFO';
};

/**
 * This was originally a stateless function, but changing to a PureComponent
 * reduced the render time of expanding a span row detail by ~50%. This is
 * even true in the case where the stateless function has the same prop types as
 * this class and arrow functions are created in the stateless function as
 * handlers to the onClick props. E.g. for now, the PureComponent is more
 * performance than the stateless function.
 */
export default class SpanBarRow extends React.PureComponent<SpanBarRowProps> {
  static defaultProps = {
    className: '',
    rpc: null,
  };

  _detailToggle = () => {
    this.props.onDetailToggled(this.props.span.spanID);
  };

  _childrenToggle = () => {
    this.props.onChildrenToggled(this.props.span.spanID);
  };

  render() {
    const {
      className,
      color,
      columnDivision,
      isChildrenExpanded,
      isDetailExpanded,
      isMatchingFilter,
      numTicks,
      rpc,
      noInstrumentedServer,
      showErrorIcon,
      getViewedBounds,
      traceStartTime,
      span,
      focusSpan,
      traceType,
      showStartTime,
    } = this.props;
    const isParent = span.hasChildren;
    const operationName = span.operationName;
    const serviceName = span.process.serviceName;
    const duration = span.duration;
    const label = formatDuration(duration);
    const viewBounds = getViewedBounds(span.startTime, span.startTime + span.duration);
    const viewStart = viewBounds.start;
    const viewEnd = viewBounds.end;
    const frontendTypeInfo = getFrontendSpanTypeInfo(span.tags || []);
    const SpanIcon = frontendTypeInfo?.icon || getAiSpanIcon(span.tags || []) || getSpanIcon(span.tags || []);
    const spanKindLabel = getSpanKindLabel(span.tags || []);
    const isFrontend = traceType === 'frontend';
    const isLlm = (span.tags || []).some((t) => typeof t.key === 'string' && t.key.startsWith('gen_ai.'));
    const llmOperationName = isLlm ? getLlmOperationName(span.tags || []) : undefined;
    const llmEndpointName = isLlm ? getLlmEndpointName(span.tags || []) : undefined;
    // 前端：根据 tags.level 判断是否展示 error 图标
    const displayErrorIcon = isFrontend ? isFrontendErrorLevel(span.tags || []) : showErrorIcon;

    const labelDetail = `${serviceName}::${operationName}`;
    let longLabel;
    let hintSide;
    if (viewStart > 1 - viewEnd) {
      longLabel = `${labelDetail} | ${label}`;
      hintSide = 'left';
    } else {
      longLabel = `${label} | ${labelDetail}`;
      hintSide = 'right';
    }

    return (
      <TimelineRow
        className={`
          span-row
          ${className || ''}
          ${isDetailExpanded ? 'is-expanded' : ''}
          ${isMatchingFilter ? 'is-matching-filter' : ''}
        `}
      >
        <TimelineRow.Cell className='span-name-column' width={columnDivision}>
          <div className={`span-name-wrapper ${isMatchingFilter ? 'is-matching-filter' : ''}`}>
            <SpanTreeOffset childrenVisible={isChildrenExpanded} span={span} onClick={isParent ? this._childrenToggle : undefined} />
            <a
              className={`span-name ${isDetailExpanded ? 'is-detail-expanded' : ''}`}
              aria-checked={isDetailExpanded}
              onClick={this._detailToggle}
              role='switch'
              style={{ borderColor: displayErrorIcon ? '#ec5b56' : color, ...(displayErrorIcon ? { color: '#ec5b56' } : {}) }}
              tabIndex={0}
            >
              <span className={`span-svc-name ${isParent && !isChildrenExpanded ? 'is-children-collapsed' : ''}`}>
                {displayErrorIcon && (
                  <span
                    style={{
                      display: 'inline-block',
                      width: 18,
                      height: 18,
                      marginRight: 5,
                      verticalAlign: 'middle',
                    }}
                  >
                    <ErrorIcon />
                  </span>
                )}
                {spanKindLabel && !isLlm && (
                  <span
                    style={{
                      display: 'inline-block',
                      background: color,
                      borderRadius: '2px',
                      padding: '0 2px',
                      fontSize: '12px',
                      lineHeight: '16px',
                      color: '#fff',
                      marginRight: '5px',
                      verticalAlign: 'middle',
                    }}
                  >
                    {spanKindLabel}
                  </span>
                )}
                {SpanIcon && !isLlm && (
                  <span
                    style={{
                      display: 'inline-block',
                      width: 18,
                      height: 18,
                      marginRight: 5,
                      verticalAlign: 'middle',
                    }}
                  >
                    <SpanIcon fill={displayErrorIcon ? '#ec5b56' : isFrontend ? color : undefined} />
                  </span>
                )}
                <span>
                  {llmOperationName ? (
                    <span
                      style={{
                        display: 'inline-block',
                        border: `1px solid ${color}`,
                        color: color,
                        borderRadius: '2px',
                        padding: '0 4px',
                        fontSize: '12px',
                        lineHeight: '18px',
                        marginRight: '4px',
                        verticalAlign: 'middle',
                      }}
                    >
                      {llmOperationName}
                    </span>
                  ) : (
                    frontendTypeInfo?.label || serviceName
                  )}
                </span>
                {rpc && (
                  <span>
                    <i className='SpanBarRow--rpcColorMarker' style={{ background: rpc.color }} />
                    {rpc.serviceName}
                  </span>
                )}
                {noInstrumentedServer && (
                  <span>
                    <i className='SpanBarRow--rpcColorMarker' style={{ background: noInstrumentedServer.color }} />
                    {noInstrumentedServer.serviceName}
                  </span>
                )}
              </span>
              <small className='endpoint-name' style={displayErrorIcon ? { color: '#808080' } : undefined}>
                {llmEndpointName || (rpc ? rpc.operationName : operationName)}
              </small>
            </a>
            {/* {span.references && span.references.length > 1 && (
              <ReferencesButton references={span.references} tooltipText='Contains multiple references' focusSpan={focusSpan}>
                <IoNetwork />
              </ReferencesButton>
            )}
            {span.subsidiarilyReferencedBy && span.subsidiarilyReferencedBy.length > 0 && (
              <ReferencesButton
                references={span.subsidiarilyReferencedBy}
                tooltipText={`This span is referenced by ${span.subsidiarilyReferencedBy.length === 1 ? 'another span' : 'multiple other spans'}`}
                focusSpan={focusSpan}
              >
                <MdFileUpload />
              </ReferencesButton>
            )} */}
          </div>
        </TimelineRow.Cell>
        <TimelineRow.Cell
          className='span-start-time-column'
          width={showStartTime ? START_TIME_COLUMN_WIDTH : 0}
          style={{ display: showStartTime ? undefined : 'none' }}
        >
          <span className='span-start-time' title={moment(span.startTime / 1000).format('MM-DD HH:mm:ss')}>
            {moment(span.startTime / 1000).format('MM-DD HH:mm:ss')}
          </span>
        </TimelineRow.Cell>
        <TimelineRow.Cell
          className='span-view'
          style={{ cursor: 'pointer' }}
          width={1 - columnDivision - (showStartTime ? START_TIME_COLUMN_WIDTH : 0)}
          onClick={this._detailToggle}
        >
          <Ticks numTicks={numTicks} />
          <SpanBar
            viewStart={viewStart}
            viewEnd={viewEnd}
            color={color}
            shortLabel={label}
            longLabel={longLabel}
            hintSide={hintSide}
            label={label}
            setLongLabel={() => {}}
            setShortLabel={() => {}}
          />
        </TimelineRow.Cell>
      </TimelineRow>
    );
  }
}
