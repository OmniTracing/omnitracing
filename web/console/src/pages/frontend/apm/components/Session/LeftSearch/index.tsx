import React, { useState, useEffect, useCallback, forwardRef, useImperativeHandle, useContext, useRef } from 'react';
import { Button, Form, Input, Radio, Space, Select, AutoComplete } from 'antd';
import { MinusCircleOutlined, PlusOutlined, LeftOutlined, RightOutlined } from '@ant-design/icons';
import { getOperations, getServiceList, getTagKeyApi, getTagValueApi } from '@/services/trace';
import { parseRange } from '@/components/TimeRangePicker';
import styles from './index.module.less';
import { debounce } from 'lodash';
import moment from 'moment';

interface Props {
  onSearch: (form: any) => void;
  service: string;
  filter: any;
}

const generateParams = (filter) => {
  if (!Object.keys(filter).length) {
    return null;
  }
  let params: any = {
    service_name: filter.fe_service_name,
    namespace: filter.namespace,
  };
  if (filter.range) {
    let parseTime = parseRange(filter.range);
    params.start_time = moment(parseTime.start).valueOf();
    params.end_time = moment(parseTime.end).valueOf();
  }
  return params;
};

function index({ onSearch, service, filter }, ref) {
  const [form] = Form.useForm();
  const [spanOptions, setSpanOptions] = useState([]);
  const [callerService, setCallerService] = useState([]);
  const [calleeService, setCalleeService] = useState([]);
  const [callerMethod, setCallerMethod] = useState([]);
  const [calleeMethod, setCalleeMethod] = useState([]);
  const [tagKeyList, setTagKeyList] = useState([]);
  const [collapsed, setCollapsed] = useState(false);

  const initialValues = {
    tags: [
      {
        name: '',
        values: [],
      },
    ],
  };

  const getOperationFn = (service) => {
    getOperations({
      serviceName: service,
    }).then((res) => {
      let arr = res?.data?.map((e) => {
        return {
          label: e,
          value: e,
        };
      });
      setSpanOptions(arr);
    });
  };

  const debounceFetcher = useCallback(debounce(getOperationFn, 800), []);

  useEffect(() => {
    if (service) {
      debounceFetcher(service);
    }
  }, [service]);

  useEffect(() => {
    const params = generateParams(filter);
    if (!params) return;

    getServiceList({ ...params, span_kind: 'client' }).then((res) => {
      console.log(res);
      let data = res.data;
      data = data.map((e) => {
        return {
          label: e.prefix,
          value: e.prefix,
          suffixList: e.suffixList,
        };
      });
      setCallerService(data);
    });
    getServiceList({ ...params, span_kind: 'server' }).then((res) => {
      console.log(res);
      let data = res.data;
      data = data.map((e) => {
        return {
          label: e.prefix,
          value: e.prefix,
          suffixList: e.suffixList,
        };
      });
      setCalleeService(data);
    });
    getTagKeyApi(params).then((res) => {
      console.log(res);
      let data = res.data;
      setTagKeyList(
        data.map((e) => {
          return {
            label: e.name + (e.desc ? `(${e.desc})` : ''),
            value: e.name,
          };
        }),
      );
    });
  }, [filter]);

  const resetForm = () => {
    form.resetFields();
  };

  const callerServiceChange = (value, option) => {
    console.log(option);
    const suffixLists = option
      ?.map((item) => item?.suffixList)
      .filter(Boolean)
      .flat();
    setCallerMethod(
      suffixLists.map((e) => {
        return {
          label: e,
          value: e,
        };
      }),
    );
  };

  const calleeServiceChange = (value, option) => {
    console.log(option);
    const suffixLists = option
      ?.map((item) => item?.suffixList)
      .filter(Boolean)
      .flat();
    setCalleeMethod(
      suffixLists.map((e) => {
        return {
          label: e,
          value: e,
        };
      }),
    );
  };

  useImperativeHandle(ref, () => ({
    setFields: (value) => {
      form?.setFieldsValue(value);
    },
  }));

  return (
    <div className={`${styles.container} ${collapsed ? styles.collapsed : ''}`}>
      <div className={styles.animator}>
        <div className={styles.content}>
          <Form className={styles.form} layout='vertical' initialValues={initialValues} form={form}>
            <div className={styles.title}>
              <div className={styles.left}>过滤器</div>
              <div className={styles.right}>
                <Button size='small' className={styles.btn1} onClick={resetForm}>
                  重置
                </Button>
                <Button type='primary' size='small' onClick={() => onSearch(form)}>
                  查询
                </Button>
              </div>
            </div>
            <Form.Item name='uid' label='uid（用户名）'>
              <Input placeholder='搜索uid' allowClear />
            </Form.Item>
            <Form.Item name='sessionId' label='Session ID'>
              <Input placeholder='Session ID' allowClear />
            </Form.Item>
            <Form.Item name='url' label='请求url'>
              <Input placeholder='请求url' allowClear />
            </Form.Item>
            <Form.Item name='time' initialValue={{ start: '', end: '' }} label='Span耗时(ms)'>
              <InputCompact />
            </Form.Item>
            <Form.Item>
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
                            ) : (
                              <></>
                            )}
                          </div>
                        }
                      >
                        <Form.Item {...restField} name={[name, 'name']}>
                          <AutoComplete
                            className='max-w-[228px]'
                            options={tagKeyList}
                            placeholder='输入标签名'
                            filterOption={(inputValue, option: any) =>
                              (option?.label || '').toString().toUpperCase().indexOf(inputValue.toUpperCase()) !== -1
                            }
                          />
                        </Form.Item>
                        <Form.Item
                          noStyle
                          shouldUpdate={(prevValues, currentValues) => prevValues.tags?.[name]?.name !== currentValues.tags?.[name]?.name}
                        >
                          {({ getFieldValue }) => {
                            const tagName = getFieldValue(['tags', name, 'name']);
                            return (
                              <Form.Item {...restField} name={[name, 'values']}>
                                <TagValueSelect tagName={tagName} filter={filter} />
                              </Form.Item>
                            );
                          }}
                        </Form.Item>
                      </Form.Item>
                    ))}
                    <Form.Item>
                      <Button type='dashed' onClick={() => add()} block icon={<PlusOutlined />}>
                        添加自定义Tag
                      </Button>
                    </Form.Item>
                  </>
                )}
              </Form.List>
            </Form.Item>
          </Form>
        </div>
      </div>
      <div onClick={() => setCollapsed(!collapsed)} className={styles.collapseBtn}>
        {collapsed ? <RightOutlined className={styles.icon} /> : <LeftOutlined className={styles.icon} />}
      </div>
    </div>
  );
}

const TagValueSelect = ({ value, onChange, tagName, filter }: any) => {
  const [options, setOptions] = useState([]);
  const prevTagNameRef = useRef(tagName);

  const debounceFetcher = useCallback(
    debounce((tagName, filter) => {
      const params = generateParams(filter);
      if (params) {
        getTagValueApi({
          ...params,
          tag_key: tagName,
        }).then((res) => {
          setOptions(
            res.data.map((item) => {
              return {
                label: item,
                value: item,
              };
            }),
          );
        });
      }
    }, 500),
    [],
  );

  useEffect(() => {
    if (prevTagNameRef.current !== tagName) {
      onChange && onChange([]);
      prevTagNameRef.current = tagName;
    }

    if (!tagName) {
      setOptions([]);
      return;
    }

    debounceFetcher(tagName, filter);
  }, [tagName, filter]);

  return <Select mode='tags' showSearch placeholder='输入标签值' options={options} value={value} onChange={onChange} />;
};

const InputCompact = (props) => {
  const { value, onChange } = props;

  return (
    <Input.Group compact>
      <Input
        value={value.start}
        onChange={(e) => {
          onChange({ start: e.target.value, end: value.end });
        }}
        style={{ width: 95, textAlign: 'center' }}
        placeholder='请输入'
      />
      <Input
        className='site-input-split'
        style={{
          width: 30,
          borderLeft: 0,
          borderRight: 0,
          pointerEvents: 'none',
        }}
        placeholder='~'
        disabled
      />
      <Input
        className='site-input-right'
        value={value.end}
        onChange={(e) => {
          onChange({ start: value.start, end: e.target.value });
        }}
        style={{
          width: 95,
          textAlign: 'center',
        }}
        placeholder='请输入'
      />
    </Input.Group>
  );
};

export default forwardRef(index);
