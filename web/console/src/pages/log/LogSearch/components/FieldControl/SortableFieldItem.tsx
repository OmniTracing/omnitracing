import React, { useState, useCallback, useEffect, useRef } from 'react';
import { useSortable } from '@dnd-kit/sortable';
import { CSS } from '@dnd-kit/utilities';
import { Tooltip, Checkbox, Input, Spin } from 'antd';
import { HolderOutlined, EyeInvisibleOutlined, CaretDownOutlined, CaretRightOutlined, LoadingOutlined } from '@ant-design/icons';
import type { FieldNameItem } from '../../types';
import styles from './index.module.less';

interface SortableFieldItemProps {
  field: FieldNameItem;
  onRemove: (fieldName: string) => void;
  onShowValues?: (fieldName: string) => void;
  /** 获取字段值列表，filterText 会传给接口进行服务端过滤 */
  onFetchValues?: (fieldName: string, filterText?: string) => Promise<{ value: string; hits: number }[]>;
  /** 添加过滤条件到搜索语句 */
  onAddFilter?: (field: string, value: string) => void;
  /** 移除过滤条件（取消勾选时） */
  onRemoveFilter?: (field: string, value: string) => void;
  /** 刷新触发器：值变化时，已展开的下拉会自动刷新数据 */
  refreshTrigger?: string;
  /** 禁用字段值下拉过滤功能 */
  disableDropdown?: boolean;
}

const SortableFieldItem: React.FC<SortableFieldItemProps> = ({
  field,
  onRemove,
  onShowValues,
  onFetchValues,
  onAddFilter,
  onRemoveFilter,
  refreshTrigger,
  disableDropdown = false,
}) => {
  const { attributes, listeners, setNodeRef, transform, transition, isDragging } = useSortable({
    id: field.value,
    transition: {
      duration: 150,
      easing: 'cubic-bezier(0.25, 1, 0.5, 1)',
    },
  });

  const style: React.CSSProperties = {
    transform: CSS.Transform.toString(transform),
    transition,
    opacity: isDragging ? 0.5 : 1,
  };

  // 下拉区域状态
  const [dropdownVisible, setDropdownVisible] = useState(false);
  const [fieldValues, setFieldValues] = useState<{ value: string; hits: number }[]>([]);
  const [valuesLoading, setValuesLoading] = useState(false);
  const [filterText, setFilterText] = useState('');
  const [checkedValues, setCheckedValues] = useState<string[]>([]);

  // 防抖定时器
  const debounceTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  // 调用接口获取字段值（支持 filterText）
  const fetchValues = useCallback(
    async (text?: string) => {
      if (!onFetchValues) return;
      setValuesLoading(true);
      try {
        const values = await onFetchValues(field.value, text);
        setFieldValues(values);
      } finally {
        setValuesLoading(false);
      }
    },
    [onFetchValues, field.value],
  );

  // filterText 变化时防抖调用接口
  useEffect(() => {
    if (!dropdownVisible) return;
    if (debounceTimer.current) clearTimeout(debounceTimer.current);
    debounceTimer.current = setTimeout(() => {
      fetchValues(filterText);
    }, 300);
    return () => {
      if (debounceTimer.current) clearTimeout(debounceTimer.current);
    };
  }, [filterText, dropdownVisible]);

  // refreshTrigger 变化时，若下拉已展开则刷新数据
  useEffect(() => {
    if (dropdownVisible) {
      fetchValues(filterText);
    }
  }, [refreshTrigger]);

  // 点击下拉按钮
  const handleToggleDropdown = useCallback(
    async (e: React.MouseEvent) => {
      e.stopPropagation();
      if (dropdownVisible) {
        setDropdownVisible(false);
        return;
      }
      setDropdownVisible(true);
    },
    [dropdownVisible, fetchValues],
  );

  // 多选框变更
  const handleCheckChange = useCallback(
    (value: string, checked: boolean) => {
      setCheckedValues((prev) => (checked ? [...prev, value] : prev.filter((v) => v !== value)));
      if (checked) {
        onAddFilter?.(field.value, value);
      } else {
        onRemoveFilter?.(field.value, value);
      }
    },
    [field.value, onAddFilter, onRemoveFilter],
  );

  return (
    <div ref={setNodeRef} style={style} className={styles.fieldItemWrapper} {...attributes}>
      {/* 主行：图标 + 字段名 + 操作按钮 */}
      <div className={styles.fieldItem}>
        {/* 左侧：查看字段值下拉按钮 */}
        {!disableDropdown &&
          (dropdownVisible ? (
            <CaretDownOutlined className={`${styles.actionIcon} ${styles.activeIcon}`} onClick={handleToggleDropdown} />
          ) : (
            <CaretRightOutlined className={styles.actionIcon} onClick={handleToggleDropdown} />
          ))}

        {/* 中间：字段名 */}
        <Tooltip title={field.value}>
          <span className={styles.fieldName}>{field.value}</span>
        </Tooltip>

        {/* 右侧：操作按钮 */}
        <div className={styles.actions}>
          <Tooltip title='移除字段'>
            <EyeInvisibleOutlined
              className={styles.actionIcon}
              onClick={(e) => {
                e.stopPropagation();
                onRemove(field.value);
              }}
            />
          </Tooltip>
          <HolderOutlined className={styles.dragIcon} {...listeners} />
        </div>
      </div>

      {/* 下拉区域：独立块，不影响主行布局 */}
      {!disableDropdown && dropdownVisible && (
        <div className={styles.valuesDropdown} onClick={(e) => e.stopPropagation()}>
          {/* 过滤输入框 */}
          <Input
            placeholder='过滤字段值...'
            value={filterText}
            onChange={(e) => setFilterText(e.target.value)}
            className={styles.valuesFilter}
            allowClear
          />
          {/* 字段值列表 */}
          <div className={styles.valuesList}>
            {valuesLoading ? (
              <div className={styles.valuesLoading}>
                <Spin indicator={<LoadingOutlined spin />} size='small' />
              </div>
            ) : fieldValues.length === 0 ? (
              <div className={styles.valuesEmpty}>暂无数据</div>
            ) : (
              fieldValues.map(({ value, hits }) => (
                <div key={value} className={styles.valueItem}>
                  <Checkbox checked={checkedValues.includes(value)} onChange={(e) => handleCheckChange(value, e.target.checked)}>
                    <span className={styles.valueRow}>
                      <Tooltip title={value} placement='leftBottom'>
                        <span className={styles.valueText}>{value}</span>
                      </Tooltip>
                      {hits > 0 && (
                        <span className={styles.valueHits}>
                          {hits >= 1000000
                            ? `${(hits / 1000000).toFixed(1).replace(/\.0$/, '')}m`
                            : hits >= 1000
                            ? `${(hits / 1000).toFixed(1).replace(/\.0$/, '')}k`
                            : hits}
                        </span>
                      )}
                    </span>
                  </Checkbox>
                </div>
              ))
            )}
          </div>
        </div>
      )}
    </div>
  );
};

export default SortableFieldItem;
