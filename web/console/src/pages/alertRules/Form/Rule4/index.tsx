import React, { useState, useEffect, useContext, useRef, useMemo, useCallback } from 'react';
import { Form, Input, Select, Card, Button, Col, Tag, Tooltip, Space, Radio, message, Checkbox, Drawer, InputNumber, Dropdown } from 'antd';
import { CloseCircleOutlined, MinusCircleOutlined, PlusOutlined, WarningOutlined, EditOutlined } from '@ant-design/icons';
import { panelBaseProps } from '../../constants';
import { getEnumList, getAlertRuleOptions, getTemplateInfo, getLogFieldNames, getLogFieldValues, getCompareOptions } from '@/services/warning';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@/utils';
import copy from 'copy-to-clipboard';
import styles from './index.module.less';
import { CommonStateContext } from '@/App';
import moment from 'moment';
import _, { cloneDeep, filter, isArray } from 'lodash';
import { parseRange } from '@/components/TimeRangePicker';
import { buildLogQuery } from '@/pages/log/LogSearch/utils';

interface Props {
  form: any;
  customConfig?: any;
  type?: number;
  from?: string;
  feType?: string;
  initialValues?: any;
}

export default function Base({ form, customConfig, type, initialValues, from: fromProp, feType }: Props) {
  const { t } = useTranslation('alertRules');
  const urlQuery = useQuery();
  const [enumData, setEnumData] = useState({
    timeEnum: [],
    operatorEnum: [],
    labelOperatorEnum: [],
  });
  const [labelList, setLabelList] = useState([]);
  const [logOptions, setLogOptions] = useState<any[]>([]);
  const { commonHeader } = useContext(CommonStateContext);
  const templateId = initialValues?.templateId || urlQuery.get('templateId');
  // 前端 APM 取 fe_service_name，后端 APM 取 service_name（兼容前端应用告警场景）
  const apmServiceName = feType === 'frontend' ? commonHeader?.fe_service_name : commonHeader?.service_name;
  const apmNamespace = commonHeader?.namespace;

  useEffect(() => {
    getEnumList().then((res) => {
      setEnumData(res);
    });
    getCompareOptions().then((res) => {
      setLogOptions(res.operators);
    });
  }, []);

  useEffect(() => {
    if (templateId) {
      getTemplateInfo(templateId).then((res) => {
        console.log('templateInfo', res);
        const { notify_template_id } = res;
        form.setFieldsValue(res);
        if (notify_template_id) {
          form.setFieldValue('setNotify', true);
          form.setFieldValue('notify_template_id', notify_template_id);
        }
        // 来自 APM 时，将模板中的 conditions 与 apmConditions 合并
        if (fromProp === 'apm' && apmServiceName) {
          const apmConditions = [
            { field: 'service.name', op: '==', values: [apmServiceName] },
            { field: 'service.namespace', op: '==', values: [apmNamespace] },
          ];
          const templateConditions: any[] = res?.log_alert_rule?.conditions || [];
          // 过滤掉模板中已有的 service.name / service.namespace 条件，再追加最新的
          const filtered = templateConditions.filter((c: any) => c?.field !== 'service.name' && c?.field !== 'service.namespace');
          form.setFieldValue(['log_alert_rule', 'conditions'], [...apmConditions, ...filtered]);
        }
      });
    }
  }, [templateId]);

  useEffect(() => {
    if (!apmServiceName) {
      return;
    }
    let parseTime = parseRange(commonHeader.range);
    const start = moment(parseTime.start).valueOf();
    const end = moment(parseTime.end).valueOf();
    let params = {
      query: `service.name: ${apmServiceName} service.namespace: ${apmNamespace}`,
      start,
      end,
    };
    getLogFieldNames(params).then((res) => {
      console.log('logFieldNames', res);
      setLabelList(res.values);
    });

    // 来自 APM 时，且不存在已有规则配置时，自动注入 service.name 和 service.namespace 条件
    if (fromProp === 'apm' && !initialValues?.log_alert_rule) {
      const apmConditions = [
        { field: 'service.name', op: '==', values: [apmServiceName] },
        { field: 'service.namespace', op: '==', values: [apmNamespace] },
      ];
      const currentConditions: any[] = form.getFieldValue(['log_alert_rule', 'conditions']) || [];
      // 过滤掉旧的 service.name / service.namespace 条件，再追加最新的
      const filtered = currentConditions.filter((c: any) => c?.field !== 'service.name' && c?.field !== 'service.namespace');
      form.setFieldValue(['log_alert_rule', 'conditions'], [...apmConditions, ...filtered]);
    }
  }, [commonHeader]);

  return (
    <Card
      {...panelBaseProps}
      id='rule4'
      title={
        <div>
          <div className='mr-2 h-6 w-6 rounded-full bg-primary text-center text-l2 text-white inline-block'>2</div>规则配置
        </div>
      }
    >
      <Form.Item label='定义匹配条件' className='mb-[32px]' required>
        <Form.List
          name={['log_alert_rule', 'conditions']}
          rules={[
            {
              validator: async (_, names) => {
                console.log('names', names);
                if (!names || names.length < 1) {
                  console.log('触发');
                  return Promise.reject(new Error('请添加维度筛选'));
                }
              },
            },
          ]}
        >
          {(fields, { add: add, remove: remove }, { errors }) => {
            return (
              <>
                <div className='space-y-'>
                  {fields.map(({ key: key, name: name, ...restField }) => {
                    const fieldValue = form.getFieldValue(['log_alert_rule', 'conditions', name, 'field']);
                    const isApmLocked = fromProp === 'apm' && fieldValue === 'service.name';
                    return (
                      <div className='flex flex-1' style={{ paddingLeft: fields.length > 1 && name === 0 ? '32px' : 0 }} key={key}>
                        <Space.Compact className='w-full'>
                          {name > 0 ? (
                            <div className='mr-2 mt-1 flex h-6 w-6 items-center justify-center rounded bg-fc-200 text-primary shrink-0'>且</div>
                          ) : null}
                          <Form.Item
                            name={[name, 'field']}
                            rules={[{ required: true, message: '请选择字段' }]}
                            className='w-[300px] shrink-0 -mr-[1px]'
                          >
                            <Select
                              getPopupContainer={(triggerNode) => triggerNode.parentNode}
                              placeholder='请选择字段'
                              showSearch
                              disabled={isApmLocked}
                              fieldNames={{ label: 'value', value: 'value' }}
                              options={labelList}
                              onChange={() => {
                                form.setFieldValue(['log_alert_rule', 'conditions', name, 'values'], []);
                              }}
                            ></Select>
                          </Form.Item>
                          <Form.Item name={[name, 'op']} rules={[{ required: true, message: '请选择' }]} className='w-[120px] shrink-0 -mr-[1px]'>
                            <Select
                              getPopupContainer={(triggerNode) => triggerNode.parentNode}
                              placeholder='请选择'
                              disabled={isApmLocked}
                              fieldNames={{ label: 'name', value: 'code' }}
                              options={logOptions}
                            ></Select>
                          </Form.Item>
                          <Form.Item shouldUpdate noStyle>
                            {({ getFieldValue }) => {
                              const field = getFieldValue(['log_alert_rule', 'conditions', name, 'field']);
                              const op = getFieldValue(['log_alert_rule', 'conditions', name, 'op']);
                              const fieldConfig = logOptions.find((item: any) => item.code === op);
                              const conditions: any[] = getFieldValue(['log_alert_rule', 'conditions']) || [];
                              const serviceName = conditions.find((c: any) => c?.field === 'service.name')?.values?.[0] || apmServiceName;
                              const serviceNamespace = conditions.find((c: any) => c?.field === 'service.namespace')?.values?.[0] || apmNamespace;
                              return (
                                <Form.Item
                                  name={[name, 'values']}
                                  rules={[{ required: fieldConfig?.has_value !== false, message: '请选择' }]}
                                  className='min-w-[300px]'
                                >
                                  <FilterSelect
                                    field={field}
                                    commonHeader={commonHeader}
                                    serviceName={serviceName}
                                    serviceNamespace={serviceNamespace}
                                    fieldConfig={fieldConfig}
                                    isApmLocked={isApmLocked}
                                  />
                                </Form.Item>
                              );
                            }}
                          </Form.Item>

                          {fields.length > 1 && !isApmLocked ? (
                            <div
                              className='ml- flex-shrink-0'
                              onClick={() => {
                                remove(name);
                              }}
                            >
                              <div className='flex h-8 w-8 cursor-pointer items-center justify-center rounded transition hover:text-primary'>
                                <MinusCircleOutlined className='h-4 w-4' />
                              </div>
                            </div>
                          ) : null}
                        </Space.Compact>
                      </div>
                    );
                  })}

                  <button
                    type='button'
                    className='ant-btn css-kstbbx ant-btn-default'
                    onClick={() => {
                      add({
                        field: '',
                        op: '==',
                        values: [],
                      });
                    }}
                  >
                    <div className='flex items-center'>
                      <PlusOutlined></PlusOutlined>
                      添加
                    </div>
                  </button>
                  <Form.ErrorList errors={errors} />
                </div>
              </>
            );
          }}
        </Form.List>
      </Form.Item>
      <Space>
        <Form.Item label='分组维度(group by)' className='mb-[32px] mr-[32px]' name={['log_alert_rule', 'group_by']}>
          <Select
            getPopupContainer={(triggerNode) => triggerNode.parentNode}
            className='w-[300px]'
            mode='multiple'
            fieldNames={{ label: 'value', value: 'value' }}
            placeholder='请选择下钻维度'
            allowClear
            options={labelList}
          />
        </Form.Item>
      </Space>

      <Form.Item label='设定告警条件' tooltip='每次检测前n分钟内聚合的数据，用于減少尖刺波动造成的误告' className='mb-[32px]' required>
        <Space align='center'>
          <Form.Item
            name={['log_alert_rule', 'window_minutes']}
            rules={[{ required: true, message: '请输入' }]}
            style={{ marginBottom: 0 }}
            className={styles.inlineFormItem}
          >
            <InputNumber style={{ width: '120px' }} min={1} addonAfter='分钟' />
          </Form.Item>
          <span>检测窗口内，符合匹配条件的日志条数，连续</span>
          <Form.Item
            name={['log_alert_rule', 'freq']}
            rules={[{ required: true, message: '请输入' }]}
            style={{ marginBottom: 0 }}
            className={styles.inlineFormItem}
          >
            <InputNumber min={1} />
          </Form.Item>
          <span>次</span>
          <span className='text-[16px]'>&gt;</span>
          <Form.Item
            name={['log_alert_rule', 'threshold']}
            rules={[{ required: true, message: '请输入' }]}
            style={{ marginBottom: 0 }}
            className={styles.inlineFormItem}
          >
            <InputNumber min={0} />
          </Form.Item>
          <span>条告警</span>
        </Space>
      </Form.Item>
      <Form.Item label='触发告警' className='mb-[32px]' name={'severity'} rules={[{ required: true, message: '请选择触发告警类型' }]}>
        <Radio.Group>
          <Radio value={1}>
            <div className={`${styles.severity} ${styles.error}`}>
              <WarningOutlined className='mr-[4px]' />
              P0级别
            </div>
          </Radio>
          <Radio value={2}>
            <div className={`${styles.severity} ${styles.warning}`}>
              <WarningOutlined className='mr-[4px]' />
              P1级别
            </div>
          </Radio>
          <Radio value={3}>
            <div className={`${styles.severity} ${styles.info}`}>
              <WarningOutlined className='mr-[4px]' />
              P2级别
            </div>
          </Radio>
        </Radio.Group>
      </Form.Item>
      <Form.Item name='cate' hidden></Form.Item>
      <Form.Item name='prod' hidden></Form.Item>
    </Card>
  );
}

const EditableTag = ({ value, closable, onClose, onChange }: any) => {
  const [editing, setEditing] = useState(false);
  const [inputValue, setInputValue] = useState(value);
  const inputRef = useRef<any>(null);

  useEffect(() => {
    setInputValue(value);
  }, [value]);

  useEffect(() => {
    if (editing) {
      inputRef.current?.focus();
    }
  }, [editing]);

  const handleEdit = () => {
    setEditing(true);
  };

  const handleBlur = () => {
    setEditing(false);
    if (inputValue && inputValue !== value) {
      onChange(inputValue);
    } else {
      setInputValue(value);
    }
  };

  const handleKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === 'Enter') {
      handleBlur();
      e.stopPropagation();
      e.preventDefault();
    }
    if (e.key === 'Delete' || e.key === 'Backspace') {
      e.stopPropagation();
    }
  };

  if (editing) {
    return (
      <Input
        ref={inputRef}
        size='small'
        style={{ width: Math.max(inputValue.length * 8 + 20, 60), maxWidth: 600, margin: '0 4px', height: 24, verticalAlign: 'top' }}
        value={inputValue}
        onChange={(e) => setInputValue(e.target.value)}
        onBlur={handleBlur}
        onKeyDown={handleKeyDown}
        onClick={(e) => e.stopPropagation()}
      />
    );
  }

  const isLongTag = value.length > 60;
  const tagContent = isLongTag ? `${value.slice(0, 60)}...` : value;

  return (
    <Tag closable={closable} onClose={onClose} style={{ marginRight: 3 }}>
      <span
        onDoubleClick={(e) => {
          e.preventDefault();
          handleEdit();
        }}
      >
        {isLongTag ? <Tooltip title={value}>{tagContent}</Tooltip> : tagContent}
      </span>
      <EditOutlined
        style={{ marginLeft: 4, cursor: 'pointer' }}
        onClick={(e) => {
          e.preventDefault();
          handleEdit();
        }}
      />
    </Tag>
  );
};

// 搜索历史 key 前缀
const HISTORY_KEY_PREFIX = 'filter_select_history_';
const MAX_HISTORY = 10;

function getHistory(field: string): string[] {
  try {
    return JSON.parse(localStorage.getItem(HISTORY_KEY_PREFIX + field) || '[]');
  } catch {
    return [];
  }
}

function saveHistory(field: string, values: string[]) {
  try {
    const prev = getHistory(field);
    const merged = _.uniq([...values, ...prev]).slice(0, MAX_HISTORY);
    localStorage.setItem(HISTORY_KEY_PREFIX + field, JSON.stringify(merged));
  } catch {}
}

const FilterSelect = ({ field, commonHeader, serviceName, serviceNamespace, value, onChange, fieldConfig, isApmLocked }: any) => {
  const [options, setOptions] = useState<any[]>([]);
  const [searchText, setSearchText] = useState('');
  const [open, setOpen] = useState(false);
  const [history, setHistory] = useState<string[]>([]);
  const prevPropsRef = useRef({ field: '' });
  const inputRef = useRef<any>(null);
  const dropdownRef = useRef<HTMLDivElement>(null);
  const disabled = fieldConfig?.has_value === false || isApmLocked;
  const multiple = fieldConfig?.multiple !== false;

  // 将外部 value（string[]）转为输入框显示的字符串
  const selectedValues: string[] = Array.isArray(value) ? value : value ? [value] : [];

  // 本地输入框 state，避免实时回写导致删除卡死
  const [localInput, setLocalInput] = useState(selectedValues.join('|'));
  const isComposingRef = useRef(false);

  // 外部 value 变化时同步到本地（仅在非用户输入时同步，避免覆盖正在编辑的内容）
  const inputDisplayValue = selectedValues.join('|');
  useEffect(() => {
    // 只有当本地输入框没有焦点时才同步外部值
    if (document.activeElement !== inputRef.current?.input) {
      setLocalInput(inputDisplayValue);
    }
  }, [inputDisplayValue]);

  useEffect(() => {
    if (fieldConfig?.has_value === false) {
      onChange([]);
    }
  }, [fieldConfig?.has_value]);

  // 打开下拉时加载历史（过滤空值）
  useEffect(() => {
    if (open && field) {
      setHistory(getHistory(field).filter(Boolean));
    }
  }, [open, field]);

  const fetchFieldValues = useCallback(
    (filterText?: string) => {
      if (!field || !commonHeader.range || fieldConfig?.has_value === false) return;
      let parseTime = parseRange(commonHeader.range);
      const start = moment(parseTime.start).valueOf();
      const end = moment(parseTime.end).valueOf();
      const fieldQuery = filterText?.trim() ? `${field}: *${filterText.trim()}*` : '';
      const query = buildLogQuery({ service_name: serviceName, namespace: serviceNamespace }, fieldQuery);
      const params = { query, field, start, end, limit: 200 };
      getLogFieldValues(params).then((res) => {
        const arr = (res?.values ?? []).map((item: any) => ({
          label: item.value,
          value: item.value,
        }));
        setOptions(arr);
      });
    },
    [field, commonHeader, fieldConfig?.has_value],
  );

  // 防抖版本
  const debouncedFetchRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const debouncedFetchFieldValues = useCallback(
    (filterText?: string) => {
      if (debouncedFetchRef.current) clearTimeout(debouncedFetchRef.current);
      debouncedFetchRef.current = setTimeout(() => fetchFieldValues(filterText), 1000);
    },
    [fetchFieldValues],
  );

  useEffect(() => {
    const prevProps = prevPropsRef.current;
    if (prevProps.field !== field) {
      fetchFieldValues();
      prevPropsRef.current = { field };
    }
  }, [field, fetchFieldValues]);

  // 搜索框过滤后的选项
  const filteredOptions = useMemo(() => {
    if (!searchText.trim()) return options;
    return options.filter((o) => String(o.value).toLowerCase().includes(searchText.trim().toLowerCase()));
  }, [options, searchText]);

  // 从输入框字符串解析出当前已选值
  const parseInputValues = (str: string): string[] =>
    str
      .split('|')
      .map((v) => v.trim())
      .filter(Boolean);

  const handleToggle = (val: string) => {
    if (multiple) {
      let next: string[];
      if (selectedValues.includes(val)) {
        next = selectedValues.filter((v) => v !== val);
      } else {
        next = [...selectedValues, val];
      }
      onChange(next);
      setLocalInput(next.join('|'));
    } else {
      // 单选：直接替换
      onChange([val]);
      setLocalInput(val);
      setOpen(false);
    }
  };

  const handleSelectAll = (checked: boolean) => {
    if (!multiple) return;
    let next: string[];
    if (checked) {
      next = _.uniq([...selectedValues, ...filteredOptions.map((o) => o.value)]);
    } else {
      const filteredSet = new Set(filteredOptions.map((o) => o.value));
      next = selectedValues.filter((v) => !filteredSet.has(v));
    }
    onChange(next);
    setLocalInput(next.join('|'));
  };

  const handleHistoryClick = (val: string) => {
    if (multiple) {
      let next: string[];
      if (selectedValues.includes(val)) {
        // 反选：移除
        next = selectedValues.filter((v) => v !== val);
      } else {
        next = [...selectedValues, val];
      }
      onChange(next);
      setLocalInput(next.join('|'));
    } else {
      onChange([val]);
      setLocalInput(val);
      setOpen(false);
    }
  };

  const allFilteredSelected = filteredOptions.length > 0 && filteredOptions.every((o) => selectedValues.includes(o.value));
  const someFilteredSelected = filteredOptions.some((o) => selectedValues.includes(o.value));

  // 输入框内容变化时更新本地 state，同时将已完整输入的值（| 分隔）同步到外部 value
  // 这样下拉框的勾选状态能实时反映输入内容
  const handleInputChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const raw = e.target.value;
    setLocalInput(raw);
    // 实时解析所有段，同步到外部 value 以驱动下拉勾选
    const vals = raw
      .split('|')
      .map((v) => v.trim())
      .filter(Boolean);
    onChange(vals);
  };

  // 失焦时过滤掉空值并同步到外部 value
  const handleInputBlur = (e: React.FocusEvent<HTMLInputElement>) => {
    const vals = e.target.value
      .split('|')
      .map((v) => v.trim())
      .filter(Boolean);
    onChange(vals);
    // 同步格式化后的值到本地
    setLocalInput(vals.join('|'));
  };

  // 按 Enter 确认当前输入
  const handleInputKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Enter') {
      e.preventDefault();
      const vals = parseInputValues(localInput);
      onChange(vals);
      setLocalInput(vals.join('|'));
      if (vals.length > 0) {
        saveHistory(field, vals);
      }
      setOpen(false);
    }
    if (e.key === 'Escape') {
      setOpen(false);
    }
  };

  const dropdownContent = (
    <div
      ref={dropdownRef}
      style={{ maxWidth: 1000, background: '#fff', borderRadius: 6, boxShadow: '0 2px 8px rgba(0,0,0,0.15)', padding: '8px 0' }}
      onMouseDown={(e) => e.preventDefault()}
    >
      {/* 搜索框 */}
      <div style={{ padding: '0 8px 8px' }}>
        <Input
          prefix={<span style={{ color: '#bfbfbf' }}>🔍</span>}
          placeholder='输入搜索'
          value={searchText}
          onChange={(e) => {
            setSearchText(e.target.value);
            debouncedFetchFieldValues(e.target.value);
          }}
          allowClear
        />
      </div>

      {/* 全选行（仅多选时显示） */}
      {multiple && (
        <div style={{ padding: '4px 12px', display: 'flex', alignItems: 'center', gap: 8, borderBottom: '1px solid #f0f0f0' }}>
          <Checkbox
            checked={allFilteredSelected}
            indeterminate={!allFilteredSelected && someFilteredSelected}
            onChange={(e) => handleSelectAll(e.target.checked)}
          >
            按结果全选（{selectedValues.length}/{filteredOptions.length}）
          </Checkbox>
        </div>
      )}

      {/* 搜索历史 */}
      {!searchText && history.length > 0 && (
        <div style={{ padding: '8px 12px', borderBottom: '1px solid #f0f0f0' }}>
          <div style={{ color: '#8c8c8c', fontSize: 12, marginBottom: 4 }}>搜索历史</div>
          <div style={{ maxHeight: 100, overflowY: 'auto', overflowX: 'auto' }}>
            {history.map((h) => (
              <div
                key={h}
                style={{ padding: '4px 0', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 8, minWidth: 'max-content' }}
                onClick={() => handleHistoryClick(h)}
              >
                {multiple && <Checkbox checked={selectedValues.includes(h)} onChange={() => handleHistoryClick(h)} />}
                <span style={{ whiteSpace: 'nowrap', color: '#333' }}>{h}</span>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* 选项列表 */}
      <div style={{ maxHeight: 240, overflowY: 'auto', overflowX: 'auto', padding: '4px 0' }}>
        {filteredOptions.map((opt) => (
          <div
            key={opt.value}
            style={{ padding: '4px 12px', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 8, minWidth: 'max-content' }}
            onClick={() => handleToggle(opt.value)}
          >
            {multiple && <Checkbox checked={selectedValues.includes(opt.value)} onChange={() => handleToggle(opt.value)} />}
            <span style={{ whiteSpace: 'nowrap', color: '#333' }}>{opt.label}</span>
          </div>
        ))}
        {filteredOptions.length === 0 && <div style={{ padding: '8px 12px', color: '#bfbfbf', textAlign: 'center', fontSize: 12 }}>暂无数据</div>}
      </div>

      {/* 底部提示 */}
      {multiple && (
        <div style={{ padding: '8px 12px 0', borderTop: '1px solid #f0f0f0', color: '#8c8c8c', fontSize: 12 }}>
          <p style={{ marginBottom: '4px' }}>-支持直接输入，多个值用 | 分割</p>
          <p style={{ marginBottom: '0' }}>- 若某项包含分隔符，需进行转义：| → %7C</p>
        </div>
      )}
    </div>
  );

  // 用隐藏 span 测量文本宽度，实现 Input 自适应
  const measureRef = useRef<HTMLSpanElement>(null);
  const [inputWidth, setInputWidth] = useState<number>(300);

  useEffect(() => {
    if (measureRef.current) {
      const w = measureRef.current.offsetWidth + 48; // 48 = padding + suffix + border
      setInputWidth(Math.min(800, Math.max(300, w)));
    }
  }, [localInput]);

  return (
    <div style={{ position: 'relative', display: 'inline-block', width: inputWidth }}>
      {/* 隐藏的测量元素 */}
      <span
        ref={measureRef}
        style={{
          position: 'absolute',
          visibility: 'hidden',
          whiteSpace: 'pre',
          fontSize: 14,
          fontFamily: 'inherit',
          pointerEvents: 'none',
        }}
      >
        {localInput || (multiple ? '请选择或输入，多值用|分割' : '请选择或输入')}
      </span>
      <Dropdown
        open={open}
        onOpenChange={(v) => {
          if (!v) {
            if (selectedValues.length > 0) {
              saveHistory(field, selectedValues);
            }
            setSearchText('');
          }
          setOpen(v);
        }}
        dropdownRender={() => dropdownContent}
        trigger={['click']}
        disabled={disabled}
        getPopupContainer={() => document.querySelector('#rule4') as HTMLElement}
      >
        <Input
          ref={inputRef}
          disabled={disabled}
          placeholder={multiple ? '请选择或输入，多值用|分割' : '请选择或输入'}
          value={localInput}
          onChange={handleInputChange}
          onKeyDown={handleInputKeyDown}
          onClick={() => {
            if (!disabled) setOpen(true);
          }}
          allowClear
          style={{ width: '100%' }}
          onBlur={handleInputBlur}
          suffix={<span style={{ color: '#bfbfbf', fontSize: 12, cursor: 'pointer' }}>▾</span>}
        />
      </Dropdown>
    </div>
  );
};
