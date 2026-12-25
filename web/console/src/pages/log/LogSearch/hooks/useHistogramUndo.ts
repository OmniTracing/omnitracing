import { useState, useCallback } from 'react';

interface TimeRange {
  start: number | string;
  end: number | string;
}

interface UseHistogramUndoResult {
  currentRange: TimeRange;
  pushRange: (range: TimeRange) => void;
  undo: () => TimeRange | null;
  canUndo: boolean;
  resetHistory: (newRange: TimeRange) => void;
}

/**
 * 直方图撤销功能管理 Hook
 * 最多保留 10 条历史记录
 */
export const useHistogramUndo = (initialRange: TimeRange): UseHistogramUndoResult => {
  const [history, setHistory] = useState<TimeRange[]>([initialRange]);
  const [currentIndex, setCurrentIndex] = useState(0);

  // 记录新的时间区间（限制最大 10 条）
  const pushRange = useCallback(
    (range: TimeRange) => {
      setHistory((prev) => {
        // 移除当前索引之后的历史
        const newHistory = prev.slice(0, currentIndex + 1);
        // 添加新区间
        const updated = [...newHistory, range];
        // 限制最大 10 条历史
        return updated.slice(-10);
      });
      setCurrentIndex((prev) => {
        // 确保索引不超过 9（10 条历史的最大索引）
        const newIndex = prev + 1;
        return Math.min(newIndex, 9);
      });
    },
    [currentIndex],
  );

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
