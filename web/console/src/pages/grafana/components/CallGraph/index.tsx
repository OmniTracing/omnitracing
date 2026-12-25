import { useEffect, useRef, useState } from 'react';
import { Badge, HoverActivate, idOf, ExtensionCategory, Graph, GraphEvent, Label, Rect, register, BaseEdge } from '@antv/g6';
import { getTraceData, getTraceDataDetail } from '@/services/paasMonitor';
import { parseRange } from '@/components/TimeRangePicker';
import React from 'react';
import moment from 'moment';
import { toPercentageRound } from '@/utils/index';
import { ReactNode } from '@antv/g6-extension-react';
import Flex from '@/components/Flex';
import { Typography, Spin } from 'antd';
import { PlusCircleOutlined, MinusCircleOutlined, WarningFilled, CheckCircleFilled } from '@ant-design/icons';
import styles from './index.module.less';
import Filter from './Filter';

const { Text } = Typography;

const COLOR_MAP = {
  ACTIVE: '#0052d9',
  WARNING: '#ff4d4f',
  DEFAULT: '#8b9baf',
  SUCCESS: '#47ca4b',
};

const DEFAULT_LEVEL = 'detailed';

class HoverElement extends HoverActivate {
  getActiveIds(event) {
    const { model, graph } = this.context;
    const { targetType, target } = event;
    const targetId = target.id;

    const ids = [targetId];
    if (targetType === 'edge') {
      const edge = model.getEdgeDatum(targetId);
      ids.push(edge.source, edge.target);
    } else if (targetType === 'node') {
      ids.push(...model.getRelatedEdgesData(targetId).map(idOf));
    }

    graph.frontElement(ids);

    return ids;
  }
}

const Node = ({ data, graph }) => {
  const source = data.data;

  const isHovered = data.states?.includes('active');
  const isSelected = data.states?.includes('selected');

  const isHealth = source?.status === 'health';

  const BorderColor = isHealth ? COLOR_MAP.DEFAULT : COLOR_MAP.WARNING;

  const color = isHovered ? COLOR_MAP.ACTIVE : BorderColor;

  const lineWidth = 1;

  const containerStyle = {
    width: '100%',
    height: '100%',
    background: '#fff',
    border: `${lineWidth}px solid ${color}`,
    borderRadius: 5,
    cursor: 'pointer',
    borderTop: `6px solid ${color}`,
  };

  const iconStyle = source?.up ? { top: '-15px' } : { bottom: '-15px' };

  const handleAddChild = () => {
    console.log('handleAddChild', data);
    graph.emit('node:addChild', { node: data });
  };

  const handleCollapseElement = () => {
    graph.emit('node:collapse', { node: data });
  };

  const toChart = () => {
    if (source.detailJumpUrl) {
      window.open(source.detailJumpUrl, '_blank');
    }
  };

  const itemWidth = source?.attrs?.length === 1 ? '100%' : '50%';

  return (
    <Flex style={containerStyle} align='center' justify='center'>
      <div onDoubleClick={toChart} className={styles.node}>
        <div className={styles.name} style={{ color: isHealth ? 'inherit' : COLOR_MAP.WARNING }}>
          {source.status === 'health' ? (
            <CheckCircleFilled className='mr-3' style={{ color: COLOR_MAP.SUCCESS, fontSize: '20px' }} />
          ) : (
            <WarningFilled className='mr-3' style={{ color: COLOR_MAP.WARNING, fontSize: '20px' }} />
          )}
          <Text style={{ maxWidth: '80%' }} ellipsis={{ tooltip: source?.nodeName }}>
            {source?.nodeName}
          </Text>
        </div>
        <div className={styles.wrapper} style={{ padding: '4px', textAlign: 'center' }}>
          <div className={styles.left}>{source?.icon && <img src={source?.icon} alt='' />}</div>
          <div className={styles.right}>
            <div className={styles.content}>
              {source?.attrs?.map((item) => {
                return (
                  <div style={{ width: itemWidth }} className={item.status === 'warning' ? styles.warning : ''} key={item.key}>
                    {item.key}：{item.value}
                  </div>
                );
              })}
              {source?.noMetric && (
                <div>
                  无数据，
                  <a target='_blank' onClick={(e) => e.stopPropagation()} href={source.guideJumpUrl}>
                    请先治理
                  </a>
                </div>
              )}
            </div>
          </div>
          {!source?.hideIcon && source?.canExpand ? (
            <PlusCircleOutlined onClick={handleAddChild} className={styles.icon} style={{ fontSize: '30px', ...iconStyle }} />
          ) : (
            <></>
          )}
        </div>
      </div>
    </Flex>
  );
};

const PerformanceDiagnosisFlowchart = ({ filter }) => {
  const containerRef = useRef<any>();
  const graph = useRef<any>();
  const modal = useRef<any>();
  const [nodeData, setNodeData] = useState<any>({});
  const [modalStyle, setModalStyle] = useState({});
  const [nodeDetail, setNodeDetail] = useState([]);
  const [loading, setLoading] = useState(false);
  const currentNodeId = useRef('');
  const hasExpandNode = useRef<string[]>([]);
  const hasInit = useRef(false);
  const extQueryParam = useRef({});
  // 用 ref 同步保存最新 filter,避免 fetchData 在异步回调 / Filter 的 onInit 中拿到旧闭包
  const filterRef = useRef<any>(filter);

  useEffect(() => {
    filterRef.current = filter;
    if (!hasInit.current) {
      return;
    }
    fetchData();
  }, [filter]);

  const fetchData = () => {
    const filter = filterRef.current || {};
    if (filter.service_name) {
      let parseTime = parseRange(filter?.range);
      const start = moment(parseTime.start).unix();
      const end = moment(parseTime.end).unix();
      setLoading(true);
      hasExpandNode.current = [];
      getTraceData({
        nodeName: filter.service_name,
        direction: 'down',
        startTime: start,
        endTime: end,
        namespace: filter.namespace,
        ...extQueryParam.current,
      }).then((data) => {
        setLoading(false);
        const { dat } = data;
        dat.nodeList?.forEach((e) => {
          e.id = e.nodeId;
          e.collapsed = true;
          if (e.data.nodeName === filter.service_name) {
            e.data.up = true;
          }
        });
        const trace = {
          nodes: dat.nodeList || [],
          edges: dat.edgeList || [],
        };
        console.log('trace', trace);
        graph.current?.destroy();
        graph.current = new Graph({
          container: containerRef.current,
          data: trace,
          node: {
            type: 'react',
            style: (d: any) => {
              const style: any = {
                component: <Node data={d} graph={graph.current} />,
                ports: [{ placement: 'top' }, { placement: 'bottom' }],
              };

              const size = [400, 160];

              Object.assign(style, {
                size,
                dx: -size[0] / 2,
                dy: -size[1] / 2,
              });
              return style;
            },
            state: {
              active: {
                halo: false,
              },
              selected: {
                halo: false,
              },
            },
          },
          edge: {
            type: 'polyline',
            style: {
              lineWidth: 3,
              radius: 20,
              stroke: '#8b9baf',
              endArrow: true,
              labelText: (d: any) => d.ext,
              labelFill: '#8b9baf',
              labelFontWeight: 600,
              labelBackground: true,
              labelBackgroundFill: '#f8f8f8',
              labelBackgroundOpacity: 1,
              labelBackgroundLineWidth: 3,
              labelBackgroundStroke: '#8b9baf',
              labelPadding: [1, 10],
              labelBackgroundRadius: 4,
              router: {
                type: 'orth',
              },
            },
            state: {
              active: {
                stroke: COLOR_MAP.ACTIVE,
                labelBackgroundStroke: COLOR_MAP.ACTIVE,
                labelFill: COLOR_MAP.ACTIVE,
              },
            },
          },
          layout: {
            type: 'dagre',
            ranksep: 160,
            rankdir: 'TB', // 方向：'TB'（从上到下）、'LR'（从左到右）
            controlPoints: true,
          },
          autoResize: true,
          animation: false,
          padding: 20,
          behaviors: ['drag-combo', 'zoom-canvas', 'drag-canvas', 'hover-element'],
          zoom: 0.5,
        });

        graph.current.render();
        setTimeout(() => {
          graph.current.fitCenter({
            when: 'always',
          });
        }, 0);

        graph.current.on('node:pointerover', (evt) => {
          console.log('evt', evt);
          modal.current.style.display = 'block';
          const item = evt.target;
          // const model = item.getModel();
          const canvas = graph.current.getCanvas();
          const rect = canvas.document.documentElement.getBoundingClientRect();
          const x = evt.client.x - rect.left + 10;
          const y = evt.client.y - rect.top - 10;
          const style = {
            left: x,
            top: y,
          };
          setModalStyle(style);
          const nodeData = item.config.style.component.props.data.data;
          setNodeData(nodeData);
          currentNodeId.current = item.id;
          setNodeDetail(nodeData.detailAttrs);
        });

        graph.current.on('node:pointerleave', () => {
          modal.current.style.display = 'none';
        });

        graph.current.on('node:addChild', (e) => {
          const { node } = e;

          const hideIcon = () => {
            let copy = { ...node };
            copy.data.hideIcon = true;
            graph.current.updateNodeData([{ id: node.id, data: copy }]);
          };

          console.log('node', node);

          hasExpandNode.current.push(node.data.nodeName);

          if (node?.data?.hasload) {
            return;
          }
          setLoading(true);
          getTraceData({
            nodeName: node.data?.nodeName,
            direction: node?.data?.up ? 'up' : 'down',
            startTime: start,
            endTime: end,
            currentNodeId: node.id,
            namespace: filter.namespace,
            ...extQueryParam.current,
          }).then(async (data) => {
            setLoading(false);
            const { dat } = data;
            console.log('hasExpandNode', hasExpandNode.current);
            if (dat.nodeList) {
              const newArray = dat.nodeList.filter((item) => item.nodeId !== node.id);
              newArray.forEach((e) => {
                // e.nodeId = e.nodeId + count.current;
                e.id = e.nodeId;
                e.data.up = node?.data?.up ? true : false;
                console.log(e);
                if (hasExpandNode.current.includes(e.data.nodeName)) {
                  e.data.hideIcon = true;
                }
              });
              const trace = {
                nodes: newArray,
                edges: dat.edgeList,
              };
              console.log('trace', trace);
              let copy = { ...node };
              copy.data.hasload = true;
              copy.data.hideIcon = true;
              console.log('copy', copy);
              graph.current.addData(trace);
              graph.current.updateNodeData([{ id: node.id, data: copy }]);
              // graph.current.render();
              // 绘制新节点和边
              await graph.current.draw();
              // 重新计算布局
              await graph.current.layout();
              graph.current.focusElement(node.id);
            } else {
              hideIcon();
              graph.current.render();
            }
          });
        });
      });
    }
  };

  const onOk = (params) => {
    extQueryParam.current = {
      extQueryParam: JSON.stringify(params),
    };
    fetchData();
  };

  const onInit = (params) => {
    extQueryParam.current = {
      extQueryParam: JSON.stringify(params),
    };
    hasInit.current = true;
    // 直接刷新页面时,filter 里的 service_name 可能是异步(commonHeader 拉回来后)才有;
    // 这里用 filterRef 读最新 filter,保证首次能正确触发 fetchData
    fetchData();
  };

  return (
    <div className={styles.container}>
      <Filter onOk={onOk} onInit={onInit} />
      <div className={styles.chart}>
        <Spin spinning={loading} className={styles.spin}>
          <div style={{ width: '100%', height: '100%' }} ref={containerRef}></div>
        </Spin>
        <div ref={modal} className={styles.tooltip} style={modalStyle}>
          <div className={styles.title}>{nodeData?.nodeName}</div>
          <div className={styles.item}>节点类型：{nodeData?.nodeType}</div>
          {nodeDetail?.map((item: any) => (
            <div className={`${styles.item} ${item.status === 'warning' ? styles.warning : ''}`}>
              <span>{item.key}：</span>
              <span>{item.value}</span>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};

export default PerformanceDiagnosisFlowchart;

register(ExtensionCategory.NODE, 'react', ReactNode);
register(ExtensionCategory.BEHAVIOR, 'hover-element', HoverElement);
