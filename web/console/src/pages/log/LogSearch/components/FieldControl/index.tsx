import React, { useState, useMemo, useCallback, useEffect, useRef } from 'react';
import { Empty, List, Tooltip, Spin, Checkbox, Input } from 'antd';
import { EyeOutlined, CaretDownOutlined, CaretRightOutlined, RightOutlined, LeftOutlined, LoadingOutlined, SearchOutlined } from '@ant-design/icons';
import { DndContext, closestCenter, KeyboardSensor, PointerSensor, useSensor, useSensors, DragEndEvent } from '@dnd-kit/core';
import { arrayMove, SortableContext, sortableKeyboardCoordinates, verticalListSortingStrategy } from '@dnd-kit/sortable';
import { restrictToVerticalAxis, restrictToParentElement } from '@dnd-kit/modifiers';
import SortableFieldItem from './SortableFieldItem';
import type { FieldNameItem } from '../../types';
import { FIELD_PANEL_WIDTH, HIDDEN_FIELDS } from '../../constants';
import styles from './index.module.less';

interface FieldControlProps {
  /** 所有可用字段（带 hits） */
  allFields: FieldNameItem[];
  /** 已选字段名列表（有序） */
  selectedFields: string[];
  /** 字段变更回调 */
  onChange: (fields: string[]) => void;
  /** 加载状态 */
  loading?: boolean;
  /** 获取字段值枚举（预留） */
  onFetchValues?: (fieldName: string, filterText?: string) => Promise<{ value: string; hits: number }[]>;
  /** 添加过滤条件到搜索语句 */
  onAddFilter?: (field: string, value: string) => void;
  /** 移除过滤条件 */
  onRemoveFilter?: (field: string, value: string) => void;
  /** 刷新触发器：值变化时，已展开的下拉会自动刷新数据 */
  refreshTrigger?: string;
  /** 禁用字段值下拉过滤功能（不显示展开箭头和下拉区域） */
  disableDropdown?: boolean;
  /** 面板默认是否收起，默认 false */
  defaultCollapsed?: boolean;
}

/** 可选字段列表项（带下拉字段值功能） */
const AvailableFieldItem: React.FC<{
  field: FieldNameItem;
  onAdd: (fieldName: string) => void;
  onFetchValues?: (fieldName: string, filterText?: string) => Promise<{ value: string; hits: number }[]>;
  onAddFilter?: (field: string, value: string) => void;
  onRemoveFilter?: (field: string, value: string) => void;
  refreshTrigger?: string;
  disableDropdown?: boolean;
}> = ({ field, onAdd, onFetchValues, onAddFilter, onRemoveFilter, refreshTrigger, disableDropdown }) => {
  const [dropdownVisible, setDropdownVisible] = useState(false);
  const [fieldValues, setFieldValues] = useState<{ value: string; hits: number }[]>([]);
  const [valuesLoading, setValuesLoading] = useState(false);
  const [filterText, setFilterText] = useState('');
  const [checkedValues, setCheckedValues] = useState<string[]>([]);

  // 防抖定时器
  const debounceTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  // 调用接口获取字段值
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
    <div className={styles.fieldItemWrapper}>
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
        <span className={styles.fieldName} title={field.value}>
          {field.value}
        </span>

        {/* 右侧：添加按钮 */}
        <div className={styles.actions}>
          <Tooltip title='添加字段'>
            <EyeOutlined className={styles.actionIcon} onClick={() => onAdd(field.value)} />
          </Tooltip>
        </div>
      </div>

      {/* 下拉区域：独立块，不影响主行布局 */}
      {!disableDropdown && dropdownVisible && (
        <div className={styles.valuesDropdown} onClick={(e) => e.stopPropagation()}>
          <Input
            placeholder='过滤字段值...'
            value={filterText}
            onChange={(e) => setFilterText(e.target.value)}
            className={styles.valuesFilter}
            allowClear
          />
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
                    <div className={styles.valueRow}>
                      <span className={styles.valueText} title={value}>
                        {value}
                      </span>
                      {hits > 0 && (
                        <span className={styles.valueHits}>{hits >= 1000 ? `${(hits / 1000).toFixed(1).replace(/\.0$/, '')}k` : hits}</span>
                      )}
                    </div>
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

const FieldControl: React.FC<FieldControlProps> = ({
  allFields,
  selectedFields,
  onChange,
  loading = false,
  onFetchValues,
  onAddFilter,
  onRemoveFilter,
  refreshTrigger,
  disableDropdown = false,
  defaultCollapsed = false,
}) => {
  // 面板收起状态
  const [panelCollapsed, setPanelCollapsed] = useState(defaultCollapsed);

  // 字段名过滤
  const [fieldFilterText, setFieldFilterText] = useState('');
  const normalizedFieldFilter = fieldFilterText.trim().toLowerCase();
  const matchesFieldFilter = useCallback(
    (fieldName: string) => !normalizedFieldFilter || fieldName.toLowerCase().includes(normalizedFieldFilter),
    [normalizedFieldFilter],
  );

  // 折叠状态
  const [collapsed, setCollapsed] = useState({
    selected: false,
    available: false,
  });

  // 拖拽传感器
  const sensors = useSensors(
    useSensor(PointerSensor, {
      activationConstraint: {
        distance: 5,
      },
    }),
    useSensor(KeyboardSensor, {
      coordinateGetter: sortableKeyboardCoordinates,
    }),
  );

  // 已选字段（带 hits 信息，过滤隐藏字段并按名称过滤）
  const selectedFieldItems = useMemo(() => {
    return selectedFields
      .filter((name) => !HIDDEN_FIELDS.includes(name as (typeof HIDDEN_FIELDS)[number]))
      .map((name) => allFields.find((f) => f.value === name))
      .filter((f): f is FieldNameItem => !!f)
      .filter((f) => matchesFieldFilter(f.value));
  }, [selectedFields, allFields, matchesFieldFilter]);

  // 可选字段（未选中的，过滤隐藏字段并按名称过滤）
  const availableFields = useMemo(() => {
    return allFields.filter(
      (f) => !selectedFields.includes(f.value) && !HIDDEN_FIELDS.includes(f.value as (typeof HIDDEN_FIELDS)[number]) && matchesFieldFilter(f.value),
    );
  }, [allFields, selectedFields, matchesFieldFilter]);

  // 过滤前的字段总数，用于过滤状态下的数量提示
  const totalSelectedFieldCount = useMemo(
    () => selectedFields.filter((name) => !HIDDEN_FIELDS.includes(name as (typeof HIDDEN_FIELDS)[number])).length,
    [selectedFields],
  );
  const totalAvailableFieldCount = useMemo(
    () => allFields.filter((f) => !selectedFields.includes(f.value) && !HIDDEN_FIELDS.includes(f.value as (typeof HIDDEN_FIELDS)[number])).length,
    [allFields, selectedFields],
  );

  // 添加字段到已选
  const handleAddField = (fieldName: string) => {
    if (!selectedFields.includes(fieldName)) {
      onChange([...selectedFields, fieldName]);
    }
  };

  // 从已选移除字段
  const handleRemoveField = (fieldName: string) => {
    onChange(selectedFields.filter((f) => f !== fieldName));
  };

  // 拖拽结束
  const handleDragEnd = (event: DragEndEvent) => {
    const { active, over } = event;
    if (over && active.id !== over.id) {
      const oldIndex = selectedFields.indexOf(active.id as string);
      const newIndex = selectedFields.indexOf(over.id as string);
      onChange(arrayMove(selectedFields, oldIndex, newIndex));
    }
  };

  // 切换折叠
  const toggleCollapse = (section: 'selected' | 'available') => {
    setCollapsed((prev) => ({ ...prev, [section]: !prev[section] }));
  };

  // 切换面板收起展开
  const togglePanelCollapse = () => {
    setPanelCollapsed((prev) => !prev);
  };

  return (
    <div className={styles.fieldControlWrapper}>
      <div className={styles.fieldControl} style={{ width: panelCollapsed ? 0 : FIELD_PANEL_WIDTH }}>
        <div className={styles.header}>
          <span className={styles.title}>显示字段</span>
          {loading && <Spin size='small' />}
        </div>

        {/* 字段过滤 */}
        <div className={styles.fieldFilter}>
          <Input
            className={styles.fieldFilterInput}
            placeholder='输入字段名过滤'
            prefix={<SearchOutlined />}
            value={fieldFilterText}
            onChange={(e) => setFieldFilterText(e.target.value)}
            allowClear
            aria-label='字段过滤'
          />
        </div>

        {/* 已选字段 */}
        <div className={styles.section}>
          <div className={styles.sectionTitle} onClick={() => toggleCollapse('selected')}>
            {collapsed.selected ? <CaretRightOutlined /> : <CaretDownOutlined />}
            <span>显示指定字段</span>
            <span className={styles.count} title={normalizedFieldFilter ? `共 ${totalSelectedFieldCount} 个显示字段` : undefined}>
              {normalizedFieldFilter ? `${selectedFieldItems.length}/${totalSelectedFieldCount}` : selectedFieldItems.length}
            </span>
          </div>

          {!collapsed.selected && (
            <div className={styles.fieldList}>
              {selectedFieldItems.length === 0 ? (
                <Empty
                  image={Empty.PRESENTED_IMAGE_SIMPLE}
                  description={normalizedFieldFilter ? '无匹配字段' : '暂无已选字段'}
                  className={styles.empty}
                />
              ) : (
                <DndContext
                  sensors={sensors}
                  collisionDetection={closestCenter}
                  onDragEnd={handleDragEnd}
                  modifiers={[restrictToVerticalAxis, restrictToParentElement]}
                >
                  <SortableContext items={selectedFieldItems.map((f) => f.value)} strategy={verticalListSortingStrategy}>
                    {selectedFieldItems.map((field) => (
                      <SortableFieldItem
                        key={field.value}
                        field={field}
                        onRemove={handleRemoveField}
                        onFetchValues={onFetchValues}
                        onAddFilter={onAddFilter}
                        onRemoveFilter={onRemoveFilter}
                        refreshTrigger={refreshTrigger}
                        disableDropdown={disableDropdown}
                      />
                    ))}
                  </SortableContext>
                </DndContext>
              )}
            </div>
          )}
        </div>

        {/* 可选字段 */}
        <div className={styles.section}>
          <div className={styles.sectionTitle} onClick={() => toggleCollapse('available')}>
            {collapsed.available ? <CaretRightOutlined /> : <CaretDownOutlined />}
            <span>可选字段</span>
            <span className={styles.count} title={normalizedFieldFilter ? `共 ${totalAvailableFieldCount} 个可选字段` : undefined}>
              {normalizedFieldFilter ? `${availableFields.length}/${totalAvailableFieldCount}` : availableFields.length}
            </span>
          </div>

          {!collapsed.available && (
            <div className={styles.fieldList}>
              {availableFields.length === 0 ? (
                <Empty
                  image={Empty.PRESENTED_IMAGE_SIMPLE}
                  description={normalizedFieldFilter ? '无匹配字段' : '暂无可选字段'}
                  className={styles.empty}
                />
              ) : (
                <List
                  size='small'
                  dataSource={availableFields}
                  renderItem={(field) => (
                    <AvailableFieldItem
                      key={field.value}
                      field={field}
                      onAdd={handleAddField}
                      onFetchValues={onFetchValues}
                      onAddFilter={onAddFilter}
                      onRemoveFilter={onRemoveFilter}
                      refreshTrigger={refreshTrigger}
                      disableDropdown={disableDropdown}
                    />
                  )}
                />
              )}
            </div>
          )}
        </div>
      </div>

      {/* 收起展开按钮 */}
      <div className={styles.collapseBtn} onClick={togglePanelCollapse}>
        {/* <Button type='text' size='small' icon={panelCollapsed ? <DoubleRightOutlined /> : <DoubleLeftOutlined />} onClick={togglePanelCollapse} /> */}
        {panelCollapsed ? <RightOutlined className={styles.icon} /> : <LeftOutlined className={styles.icon} />}
      </div>
    </div>
  );
};

export default FieldControl;
