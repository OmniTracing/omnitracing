import React, { useState, useEffect, useMemo, forwardRef, useImperativeHandle } from 'react';
import { Button, Form, Input, Radio, AutoComplete, Tooltip } from 'antd';
import { MinusCircleOutlined, PlusOutlined, LeftOutlined, RightOutlined } from '@ant-design/icons';
import { getTagKeyApi, getTagValueApi } from '@/services/trace';
import { parseRange } from '@/components/TimeRangePicker';
import { TagValueSelect, InputCompact } from '@/pages/tracePage/List/LeftSearch';
import styles from '@/pages/tracePage/List/LeftSearch/index.module.less';
import moment from 'moment';
import { ConversationRow, ConversationSearchValues } from './types';
import { extractMessageText, uniqueValues } from './utils';

interface Props {
  filter: any;
  rows?: ConversationRow[];
  onSearch: (values: ConversationSearchValues) => void;
}

export interface LeftSearchRef {
  setFields: (values: ConversationSearchValues) => void;
  getValues: () => ConversationSearchValues;
}

export const initialSearchValues: ConversationSearchValues = {
  status: 'all',
  order: 'desc',
  time: { start: '', end: '' },
  tags: [{ name: '', values: [] }],
};

const SUGGEST_TAG_KEYS = ['gen_ai.conversation.id', 'gen_ai.agent.id', 'gen_ai.agent.name', 'gen_ai.user.id'] as const;

const toAutoOptions = (values: (string | undefined)[]) =>
  uniqueValues(values.map((v) => v?.trim())).map((v) => ({
    label: (
      <Tooltip
        placement='right'
        overlayStyle={{ maxWidth: 420 }}
        title={<div style={{ maxHeight: 300, overflow: 'auto', whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>{v}</div>}
      >
        <div style={{ overflow: 'hidden', whiteSpace: 'nowrap', textOverflow: 'ellipsis' }}>{v.replace(/\s+/g, ' ')}</div>
      </Tooltip>
    ),
    value: v,
  }));

const matchOption = (inputValue: string, option: any) =>
  (option?.value || '').toString().toLowerCase().includes(inputValue.toLowerCase());

function LeftSearch({ filter, rows = [], onSearch }: Props, ref) {
  const [form] = Form.useForm<ConversationSearchValues>();
  const [tagKeyList, setTagKeyList] = useState<{ label: string; value: string }[]>([]);
  const [tagValuesMap, setTagValuesMap] = useState<Record<string, string[]>>({});
  const [collapsed, setCollapsed] = useState(false);

  useEffect(() => {
    if (!filter?.service_name || !filter?.namespace || !filter?.range) return;
    const parsed = parseRange(filter.range);
    const scope = {
      service_name: filter.service_name,
      namespace: filter.namespace,
      start_time: moment(parsed.start).valueOf(),
      end_time: moment(parsed.end).valueOf(),
    };
    getTagKeyApi(scope).then((res) => {
      setTagKeyList(
        (res?.data || []).map((e) => ({
          label: e.name + (e.desc ? `(${e.desc})` : ''),
          value: e.name,
        })),
      );
    });
    Promise.all(
      SUGGEST_TAG_KEYS.map((tag_key) =>
        getTagValueApi({ ...scope, tag_key })
          .then((res) => [tag_key, Array.isArray(res?.data) ? res.data : []] as const)
          .catch(() => [tag_key, []] as const),
      ),
    ).then((entries) => {
      setTagValuesMap(Object.fromEntries(entries));
    });
  }, [filter?.service_name, filter?.namespace, JSON.stringify(filter?.range)]);

  const suggestOptions = useMemo(() => {
    const traces = rows.flatMap((r) => r.detail?.traces || []);
    return {
      conversation_id: toAutoOptions([
        ...(tagValuesMap['gen_ai.conversation.id'] || []),
        ...rows.map((r) => r.id),
      ]),
      agent_id: toAutoOptions([
        ...(tagValuesMap['gen_ai.agent.id'] || []),
        ...traces.map((t) => t.agent_id || t.tags?.['gen_ai.agent.id']),
      ]),
      agent_name: toAutoOptions([
        ...(tagValuesMap['gen_ai.agent.name'] || []),
        ...traces.map((t) => t.agent_name || t.tags?.['gen_ai.agent.name']),
      ]),
      user_id: toAutoOptions([
        ...(tagValuesMap['gen_ai.user.id'] || []),
        ...traces.map((t) => t.user_id || t.tags?.['gen_ai.user.id']),
      ]),
      input: toAutoOptions(
        traces.flatMap((t) =>
          (t.msgs || [])
            .filter((m) => m.role === 'user')
            .map((m) => extractMessageText(m.content).trim().slice(0, 256)),
        ),
      ),
    };
  }, [rows, tagValuesMap]);

  useImperativeHandle(ref, () => ({
    setFields: (values) => form.setFieldsValue(values),
    getValues: () => ({ ...initialSearchValues, ...form.getFieldsValue() }),
  }));

  const submit = (values: ConversationSearchValues) => onSearch({ ...initialSearchValues, ...values });

  const reset = () => {
    form.resetFields();
    onSearch({ ...initialSearchValues });
  };

  return (
    <div className={`${styles.container} ${collapsed ? styles.collapsed : ''}`}>
      <div className={styles.animator}>
        <div className={styles.content}>
          <Form className={styles.form} layout='vertical' initialValues={initialSearchValues} form={form} onFinish={submit}>
            <div className={styles.title}>
              <div className={styles.left}>过滤器</div>
              <div className={styles.right}>
                <Button size='small' className={styles.btn1} onClick={reset}>
                  重置
                </Button>
                <Button type='primary' size='small' htmlType='submit'>
                  查询
                </Button>
              </div>
            </div>
            <Form.Item name='order' label='排序'>
              <Radio.Group optionType='button' size='small'>
                <Radio.Button value='asc'>时间升序</Radio.Button>
                <Radio.Button value='desc'>时间降序</Radio.Button>
              </Radio.Group>
            </Form.Item>
            <Form.Item name='conversation_id' label='会话 ID'>
              <AutoComplete
                options={suggestOptions.conversation_id}
                filterOption={matchOption}
                placeholder='gen_ai.conversation.id'
                allowClear
              />
            </Form.Item>
            <Form.Item name='trace_id' label='Trace ID'>
              <Input placeholder='Trace ID' allowClear />
            </Form.Item>
            <Form.Item name='agent_id' label='Agent ID'>
              <AutoComplete
                options={suggestOptions.agent_id}
                filterOption={matchOption}
                placeholder='精确匹配'
                allowClear
              />
            </Form.Item>
            <Form.Item name='agent_name' label='Agent 名称'>
              <AutoComplete
                options={suggestOptions.agent_name}
                filterOption={matchOption}
                placeholder='模糊匹配'
                allowClear
              />
            </Form.Item>
            <Form.Item name='user_id' label='用户 ID'>
              <AutoComplete
                options={suggestOptions.user_id}
                filterOption={matchOption}
                placeholder='精确匹配'
                allowClear
              />
            </Form.Item>
            <Form.Item name='input' label='输入内容' tooltip='匹配 Agent 请求内容，仅支持前 256 个字符'>
              <AutoComplete
                options={suggestOptions.input}
                filterOption={matchOption}
                placeholder='包含关键词'
                allowClear
              />
            </Form.Item>
            <Form.Item name='status' label='调用状态'>
              <Radio.Group optionType='button' size='small'>
                <Radio.Button value='all'>全部</Radio.Button>
                <Radio.Button value='success'>成功</Radio.Button>
                <Radio.Button value='error'>失败</Radio.Button>
              </Radio.Group>
            </Form.Item>
            <Form.Item name='time' label='链路耗时(ms)'>
              <InputCompact />
            </Form.Item>
            <Form.List name='tags'>
              {(fields, { add, remove }) => (
                <>
                  {fields.map(({ key, name, ...restField }) => (
                    <Form.Item
                      key={key}
                      className={styles.tagItem}
                      label={
                        <div className={styles.tagLabel}>
                          <div className={styles.name}>自定义Tag搜索</div>
                          {fields.length > 1 ? (
                            <div className={styles.remove}>
                              <MinusCircleOutlined onClick={() => remove(name)} />
                            </div>
                          ) : null}
                        </div>
                      }
                    >
                      <Form.Item {...restField} name={[name, 'name']}>
                        <AutoComplete
                          className='max-w-[228px]'
                          options={tagKeyList}
                          placeholder='输入标签名'
                          filterOption={(inputValue, option: any) => (option?.label || '').toString().toUpperCase().indexOf(inputValue.toUpperCase()) !== -1}
                        />
                      </Form.Item>
                      <Form.Item noStyle shouldUpdate={(prev, cur) => prev.tags?.[name]?.name !== cur.tags?.[name]?.name}>
                        {({ getFieldValue }) => (
                          <Form.Item {...restField} name={[name, 'values']}>
                            <TagValueSelect tagName={getFieldValue(['tags', name, 'name'])} filter={filter} />
                          </Form.Item>
                        )}
                      </Form.Item>
                    </Form.Item>
                  ))}
                  <Form.Item>
                    <Button type='dashed' onClick={() => add({ name: '', values: [] })} block icon={<PlusOutlined />}>
                      添加自定义Tag
                    </Button>
                  </Form.Item>
                </>
              )}
            </Form.List>
          </Form>
        </div>
      </div>
      <div onClick={() => setCollapsed(!collapsed)} className={styles.collapseBtn}>
        {collapsed ? <RightOutlined className={styles.icon} /> : <LeftOutlined className={styles.icon} />}
      </div>
    </div>
  );
}

export default forwardRef<LeftSearchRef, Props>(LeftSearch);
