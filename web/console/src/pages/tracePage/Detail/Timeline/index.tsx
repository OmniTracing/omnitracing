import React, { useEffect, useState, useRef } from 'react';
import createGlobalState from 'react-use/esm/factory/createGlobalState';
import { throttle } from 'lodash';
import TimelineHeaderRow from './TimelineHeaderRow';
import VirtualizedTraceView from './VirtualizedTraceView';
import { Accessors } from './ScrollManager';
import { TTraceTimeline } from './VirtualizedTraceView';
import DetailState from './SpanDetail/DetailState';
import { Trace } from '../../type';
import { IViewRange, ViewRangeTimeUpdate, TUpdateViewRangeTimeFunction } from '../types';

interface IProps {
  trace: Trace;
  viewRange: IViewRange;
  updateNextViewRangeTime: (update: ViewRangeTimeUpdate) => void;
  updateViewRangeTime: TUpdateViewRangeTimeFunction;
  registerAccessors: (accessors: Accessors) => void;
  scrollToFirstVisibleSpan: () => void;
  onSpanClick: (spanID: string) => void;
  findMatchesIDs?: Set<string> | null;
  traceType?: string;
  onViewTrace?: (traceId: string) => void;
}

export type TSpanIdValue = { span_id: string };

const START_TIME_COLUMN_WIDTH = 0.1;

function newInitialState(): TTraceTimeline {
  return {
    childrenHiddenIDs: new Set(),
    detailStates: new Map(),
    hoverIndentGuideIds: new Set(),
    shouldScrollToFirstUiFindMatch: false,
    spanNameColumnWidth: 0.65,
    traceID: null,
  };
}
export const useTraceTimeline = createGlobalState<TTraceTimeline>(newInitialState());

export default function TraceDetailTimeline(props: IProps) {
  const contentRef = useRef<any>(null);
  const {
    trace,
    viewRange,
    updateNextViewRangeTime,
    updateViewRangeTime,
    registerAccessors,
    scrollToFirstVisibleSpan,
    onSpanClick,
    findMatchesIDs,
    traceType,
    onViewTrace,
  } = props;
  const [spanNameColumnWidth, setSpanNameColumnWidth] = useState(0.65);
  const [contentHeight, setContentHeight] = useState<number>(0);
  const [containerWidth, setContainerWidth] = useState<number>(0);
  const [traceTimeLine, setTraceTimeLine] = useTraceTimeline();

  // 开始时间列仅在前端 trace 且右侧详情未打开时展示
  const showStartTime = traceType === 'frontend' && traceTimeLine.detailStates.size === 0;
  const startTimeColumnWidth = showStartTime ? START_TIME_COLUMN_WIDTH : 0;

  // 根据时间轴列的实际像素宽度动态计算刻度数量，避免窄宽度下 label 重叠
  const numTicks = React.useMemo(() => {
    const timelineWidth = containerWidth * (1 - spanNameColumnWidth - startTimeColumnWidth);
    if (!timelineWidth) return 5;
    // 每个 label 预估需要 ~140px 才能不重叠（中文时间标签较宽）
    const count = Math.floor(timelineWidth / 140);
    return Math.min(5, Math.max(2, count));
  }, [containerWidth, spanNameColumnWidth, startTimeColumnWidth]);

  const handleCollapseAll = () => {
    const parentIds = new Set<string>();
    trace?.spans.forEach((span) => {
      if (span.hasChildren) {
        parentIds.add(span.spanID);
      }
    });
    setTraceTimeLine({ ...traceTimeLine, childrenHiddenIDs: parentIds });
  };

  const handleExpandAll = () => {
    setTraceTimeLine({ ...traceTimeLine, childrenHiddenIDs: new Set() });
  };

  const handleExpandOne = () => {
    const newHiddenIDs = new Set(traceTimeLine.childrenHiddenIDs);
    const parentMap = new Map<string, string>();
    trace?.spans.forEach((span) => {
      const parentRef = span.references?.find((ref) => ref.refType === 'CHILD_OF');
      if (parentRef) {
        parentMap.set(span.spanID, parentRef.spanID);
      }
    });

    traceTimeLine.childrenHiddenIDs.forEach((id) => {
      const parentID = parentMap.get(id);
      if (!parentID || !traceTimeLine.childrenHiddenIDs.has(parentID)) {
        newHiddenIDs.delete(id);
      }
    });
    setTraceTimeLine({ ...traceTimeLine, childrenHiddenIDs: newHiddenIDs });
  };

  const handleCollapseOne = () => {
    const newHiddenIDs = new Set(traceTimeLine.childrenHiddenIDs);
    const childrenMap = new Map<string, string[]>();
    const spanMap = new Map<string, any>();

    trace?.spans.forEach((span) => {
      spanMap.set(span.spanID, span);
      const parentRef = span.references?.find((ref) => ref.refType === 'CHILD_OF');
      if (parentRef) {
        const parentID = parentRef.spanID;
        if (!childrenMap.has(parentID)) childrenMap.set(parentID, []);
        childrenMap.get(parentID)!.push(span.spanID);
      }
    });

    const spansToHide: string[] = [];

    trace?.spans.forEach((span) => {
      if (span.hasChildren && !newHiddenIDs.has(span.spanID)) {
        const childrenIDs = childrenMap.get(span.spanID) || [];
        let allChildrenHiddenOrLeaf = true;
        for (const childID of childrenIDs) {
          const childSpan = spanMap.get(childID);
          if (childSpan && childSpan.hasChildren && !newHiddenIDs.has(childID)) {
            allChildrenHiddenOrLeaf = false;
            break;
          }
        }

        if (allChildrenHiddenOrLeaf) {
          spansToHide.push(span.spanID);
        }
      }
    });

    spansToHide.forEach((id) => newHiddenIDs.add(id));
    setTraceTimeLine({ ...traceTimeLine, childrenHiddenIDs: newHiddenIDs });
  };

  function childrenToggle(span_id) {
    const childrenHiddenIDs = new Set(traceTimeLine.childrenHiddenIDs);
    if (childrenHiddenIDs.has(span_id)) {
      childrenHiddenIDs.delete(span_id);
    } else {
      childrenHiddenIDs.add(span_id);
    }
    setTraceTimeLine({ ...traceTimeLine, childrenHiddenIDs });
  }

  function detailToggle(spanID) {
    console.log('detailToggle', spanID);
    const detailStates = new Map(traceTimeLine.detailStates);
    if (detailStates.has(spanID)) {
      detailStates.delete(spanID);
    } else {
      detailStates.set(spanID, new DetailState());
    }
    setTraceTimeLine({ ...traceTimeLine, detailStates });
  }

  function detailSubsectionToggle(subSection: 'tags' | 'process' | 'logs' | 'warnings' | 'references', spanID) {
    const old = traceTimeLine.detailStates.get(spanID);
    if (!old) {
      return traceTimeLine;
    }
    let detailState;
    if (subSection === 'tags') {
      detailState = old.toggleTags();
    } else if (subSection === 'process') {
      detailState = old.toggleProcess();
    } else if (subSection === 'warnings') {
      detailState = old.toggleWarnings();
    } else if (subSection === 'references') {
      detailState = old.toggleReferences();
    } else {
      detailState = old.toggleLogs();
    }
    const detailStates = new Map(traceTimeLine.detailStates);
    detailStates.set(spanID, detailState);
    setTraceTimeLine({ ...traceTimeLine, detailStates });
  }

  const detailTagsToggle = detailSubsectionToggle.bind(null, 'tags');
  const detailProcessToggle = detailSubsectionToggle.bind(null, 'process');
  const detailLogsToggle = detailSubsectionToggle.bind(null, 'logs');
  const detailWarningsToggle = detailSubsectionToggle.bind(null, 'warnings');
  const detailReferencesToggle = detailSubsectionToggle.bind(null, 'references');

  function detailLogItemToggle(spanID, logItem) {
    const old = traceTimeLine.detailStates.get(spanID);
    if (!old) {
      return traceTimeLine;
    }
    const detailState = old.toggleLogItem(logItem);
    const detailStates = new Map(traceTimeLine.detailStates);
    detailStates.set(spanID, detailState);
    setTraceTimeLine({ ...traceTimeLine, detailStates });
  }

  function setTrace(trace: Trace) {
    const { traceID, spans } = trace;
    if (traceID === traceTimeLine.traceID) {
      return traceTimeLine;
    }
    const { spanNameColumnWidth } = traceTimeLine;

    setTraceTimeLine({ ...newInitialState(), spanNameColumnWidth, traceID: traceID });
  }

  const calcRow = () => {
    if (contentRef.current) {
      const { clientWidth, clientHeight } = contentRef.current;
      if (clientHeight && clientWidth) {
        setContentHeight(clientHeight);
        setContainerWidth(clientWidth);
      }
    }
  };

  const resizeTable = throttle(() => {
    calcRow();
  }, 100);

  useEffect(() => {
    calcRow();
    window.addEventListener('resize', resizeTable);
    let ro: ResizeObserver | null = null;
    if (typeof ResizeObserver !== 'undefined' && contentRef.current) {
      ro = new ResizeObserver(() => {
        resizeTable();
      });
      ro.observe(contentRef.current);
    }
    return () => {
      window.removeEventListener('resize', resizeTable);
      if (ro && contentRef.current) {
        ro.unobserve(contentRef.current);
        ro.disconnect();
      }
    };
  }, []);

  useEffect(() => {
    calcRow();
  }, [traceTimeLine]);

  return (
    <div className='tracing-detail-timeline' ref={contentRef} style={{ height: '100%', display: 'flex', flexDirection: 'column' }}>
      <TimelineHeaderRow
        contentHeight={contentHeight}
        duration={trace.duration}
        nameColumnWidth={spanNameColumnWidth}
        numTicks={numTicks}
        onCollapseAll={handleCollapseAll}
        onCollapseOne={handleCollapseOne}
        onColummWidthChange={setSpanNameColumnWidth}
        onExpandAll={handleExpandAll}
        onExpandOne={handleExpandOne}
        viewRangeTime={viewRange.time}
        updateNextViewRangeTime={updateNextViewRangeTime}
        updateViewRangeTime={updateViewRangeTime}
        traceType={traceType}
        showStartTime={showStartTime}
      />
      <VirtualizedTraceView
        {...traceTimeLine}
        spanNameColumnWidth={spanNameColumnWidth}
        numTicks={numTicks}
        showStartTime={showStartTime}
        childrenToggle={childrenToggle}
        detailToggle={detailToggle}
        detailTagsToggle={detailTagsToggle}
        detailProcessToggle={detailProcessToggle}
        detailLogsToggle={detailLogsToggle}
        detailWarningsToggle={detailWarningsToggle}
        detailReferencesToggle={detailReferencesToggle}
        detailLogItemToggle={detailLogItemToggle}
        currentViewRangeTime={viewRange.time.current}
        setTrace={setTrace}
        setSpanNameColumnWidth={setSpanNameColumnWidth}
        focusUiFindMatches={() => {}}
        clearShouldScrollToFirstUiFindMatch={() => {}}
        findMatchesIDs={findMatchesIDs}
        trace={trace}
        scrollToFirstVisibleSpan={scrollToFirstVisibleSpan}
        registerAccessors={registerAccessors}
        onSpanClick={onSpanClick}
        traceType={traceType}
        onViewTrace={onViewTrace}
      />
    </div>
  );
}
