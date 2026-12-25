/*
 * Copyright 2022 Nightingale Team
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */
import React, { useState, useContext, useEffect, createContext } from 'react';
import { Form, Space, Button, notification, message, Tooltip } from 'antd';
import { Trans, useTranslation } from 'react-i18next';
import { useHistory, useParams, Link } from 'react-router-dom';
import _, { isArray, set } from 'lodash';
import { CommonStateContext } from '@/App';
import { addStrategy, EditStrategy, prometheusQuery, validateRule } from '@/services/warning';
import { getBaseConfig } from '@/services/strategy';
import Base from './Base';
import Rule from './Rule';
import Rule2 from './Rule2';
import Rule3 from './Rule3';
import Rule4 from './Rule4';
import Effective from './Effective';
import Notify from './Notify';
import Dispatch from './Dispatch';
import { getFirstDatasourceId, processFormValues, processInitialValues } from './utils';
import { defaultValues } from './constants';
import { useQuery } from '@/utils';

interface IProps {
  type?: number; // 空: 新增 1:编辑 2:克隆 3:查看
  initialValues?: any;
  ruleType?: 1 | 2 | 3 | 4;
  customConfig?: any; // 从指标图点配置会传这个参数
  onSuccess?: () => void; // 保存成功回调，有此回调时不跳转路由
  onClose?: () => void;
  from?: string; // 来源标识，如 'apm'
  feType?: 'frontend' | 'backend'; // 前端 APM 取 fe_service_name，后端取 service_name
}

export const FormStateContext = createContext({
  disabled: false,
});

export default function index(props: IProps) {
  const { type, initialValues, ruleType, customConfig, onSuccess, onClose, from: fromProp, feType } = props;
  const history = useHistory();
  const { bgid } = useParams<{ bgid: string }>();
  const { t } = useTranslation('alertRules');
  const [form] = Form.useForm();
  const { groupedDatasourceList, licenseRulesRemaining, businessGroup, commonHeader } = useContext(CommonStateContext);
  // 前端 APM 取 fe_service_name，后端 APM 取 service_name
  const apmServiceName = feType === 'frontend' ? commonHeader?.fe_service_name : commonHeader?.service_name;
  const [baseConfig, setBaseConfig] = useState<any>({
    userList: [],
    templateList: [],
    userGroupList: [],
    alertChannelList: [],
  });
  const [rule, setRule] = useState(1);
  const [source, setSource] = useState('');
  const urlQuery = useQuery();
  const setNotify = Form.useWatch('setNotify', form);
  const [notifyTab, setNotifyTab] = useState('1');

  console.log('businessGroupForm', businessGroup);

  const disabled = type === 3;
  const handleCheck = async (values) => {
    if (values.cate === 'prometheus') {
      if (values.rule_config.checked && values.prod === 'anomaly') {
        message.warning('请先校验指标');
        return;
      }
    } else if (type !== 1) {
      if (licenseRulesRemaining === 0 && values.prod === 'anomaly') {
        message.error('可添加的智能告警规则数量已达上限，请联系客服');
      }
    }
  };
  const handleMessage = (res) => {
    if (type === 1) {
      if (res.err) {
        message.error(res.error);
      } else {
        message.success(t('common:success.modify'));
        if (onSuccess) {
          onSuccess();
        } else {
          history.push('/alert-rules');
        }
      }
    } else {
      const { dat } = res;
      let errorNum = 0;
      const msg = Object.keys(dat).map((key) => {
        dat[key] && errorNum++;
        return dat[key];
      });

      if (!errorNum) {
        message.success(`${type === 2 ? t('common:success.clone') : t('common:success.add')}`);
        if (onSuccess) {
          onSuccess();
        } else {
          history.push('/alert-rules');
        }
      } else {
        message.error(t(msg));
      }
    }
  };

  const ruleForm = () => {
    if (rule === 1) {
      return <Rule form={form} />;
    }
    if (rule === 2) {
      return <Rule2 form={form} />;
    }
    if (rule === 3) {
      return (
        <Rule3
          form={form}
          customConfig={customConfig}
          type={type}
          initialValues={initialValues}
          from={fromProp || urlQuery.get('from') || undefined}
          feType={feType}
        />
      );
    }
    if (rule === 4) {
      return <Rule4 form={form} initialValues={initialValues} from={fromProp || urlQuery.get('from') || undefined} feType={feType} />;
    }
  };

  useEffect(() => {
    console.log('initialValues', type, processInitialValues(initialValues));
    if (type === 1 || type === 2 || type === 3) {
      form.setFieldsValue(processInitialValues(initialValues));
    } else {
      form.setFieldsValue(defaultValues);
    }
  }, [initialValues]);

  useEffect(() => {
    console.log('businessGroup?.ids', businessGroup?.ids);
    if (businessGroup?.ids) {
      getBaseConfig(businessGroup?.ids).then((data) => {
        data?.userGroupList.forEach((e) => {
          e.value = e.value + '';
        });
        data?.userList.forEach((e) => {
          e.value = e.value + '';
        });
        setBaseConfig(data || {});
      });
    }
  }, [businessGroup?.ids]);

  useEffect(() => {
    // 优先从 initialValues 读取（弹窗场景），其次从 urlQuery 读取（路由场景）
    const simple = urlQuery.get('simple');
    const templateId = initialValues?.templateId || urlQuery.get('templateId');
    const source = initialValues?.rule_type || urlQuery.get('rule_type');
    if (simple) {
      setRule(2);
    }
    if (templateId) {
      setRule(3);
    }
    if (source === 'promql_metric_group') {
      setRule(3);
    }
    if (source === 'vlogs') {
      setRule(4);
    }
    if (simple) {
      form.setFieldValue('prom_ql_builder', {
        category: '',
        metric_selects: [
          {
            condition: 'and',
            operate: '',
            value: [],
          },
        ],
        label_filters: [
          {
            key: '',
            operate: '==',
            value: [],
          },
        ],
      });
    }
    if (source) {
      setSource(source);
    }
  }, [urlQuery, initialValues?.templateId, initialValues?.rule_type]);

  useEffect(() => {
    if (ruleType) {
      setRule(ruleType);
    }
  }, [ruleType]);

  return (
    <FormStateContext.Provider
      value={{
        disabled,
      }}
    >
      <Form form={form} layout='vertical' disabled={disabled} style={{ overflow: 'hidden auto' }}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 10, padding: '10px 10px 0 10px', marginBottom: 24 }}>
          <Form.Item name='disabled' hidden>
            <div />
          </Form.Item>
          <Base />
          {ruleForm()}
          <Dispatch
            baseConfig={baseConfig}
            setNotify={setNotify}
            form={form}
            initialValues={initialValues}
            notifyTab={notifyTab}
            notifyChange={setNotifyTab}
          />
          <Effective />
          {/* <Notify disabled={disabled} form={form} /> */}
          {!disabled && (
            <Space>
              <Button
                type='primary'
                onClick={() => {
                  form
                    .validateFields()
                    .then(async (values) => {
                      console.log('values', values);
                      handleCheck(values);
                      if (source) {
                        values.rule_type = source;
                      }
                      if (initialValues?.rule_type) {
                        values.rule_type = initialValues.rule_type;
                      }
                      if (customConfig) {
                        values.metric_alert_rule.relate_dashboard = {
                          dashboard_type: 'CUSTOM_METRIC',
                          relate_id: customConfig.data.id + '',
                        };
                      }
                      if (rule === 3) {
                        if (values.metric_alert_rule.target_ids) {
                          values.metric_alert_rule.target_ids = isArray(values.metric_alert_rule.target_ids)
                            ? values.metric_alert_rule.target_ids
                            : [values.metric_alert_rule.target_ids];
                        }
                        if (fromProp === 'apm') {
                          values.target_id = apmServiceName || '';
                        }
                      }
                      if (rule === 4) {
                        if (fromProp === 'apm') {
                          values.target_id = apmServiceName || '';
                        }
                        values.prom_for_trigger_times = values.log_alert_rule.freq;
                        values.prom_eval_interval = 60;
                        values.cate = 'vlogs';
                      }
                      const data = processFormValues(values) as any;
                      if (notifyTab === '1') {
                        delete data.notify_transform_rule;
                      }
                      if (notifyTab === '2') {
                        delete data.notify_template_id;
                      }
                      console.log('data', data);
                      if (type === 1) {
                        const res = await EditStrategy(data, initialValues.group_id, initialValues.id);
                        handleMessage(res);
                      } else {
                        const curBusiId = initialValues?.group_id || businessGroup.id;
                        const res = await addStrategy([data], curBusiId);
                        handleMessage(res);
                      }
                    })
                    .catch((err) => {
                      console.error(err);
                    });
                }}
              >
                {t('common:btn.save')}
              </Button>
              {fromProp === 'apm' || urlQuery.get('from') === 'apm' ? (
                <Button
                  onClick={() => {
                    if (onClose) onClose();
                  }}
                >
                  {t('common:btn.cancel')}
                </Button>
              ) : (
                <Link to='/alert-rules'>
                  <Button>{t('common:btn.cancel')}</Button>
                </Link>
              )}
            </Space>
          )}
        </div>
      </Form>
    </FormStateContext.Provider>
  );
}
