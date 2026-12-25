import { Input, Form, Button, message, Typography, Select, Divider } from 'antd';
import React, { useEffect, useState, FC, useRef, useContext, useMemo } from 'react';
import { addAlertTemplate, alertTemplateDetail, updatealertTemplate, templateNotify, templateConfig, mockNotify } from '@/services/alert';
import PageLayout from '@/components/pageLayout';
import { useTranslation } from 'react-i18next';
import { useParams, useHistory, useLocation } from 'react-router-dom';
import ReactMarkdown from '@/components/Markdown';
import queryString from 'query-string';
import { CommonStateContext } from '@/App';
import { debounce, set } from 'lodash';
import { getIncidentst } from '@/services/alert';
import moment from 'moment';
import styles from './index.module.less';

const { TextArea } = Input;

const Index: FC = () => {
  const { t } = useTranslation('');
  const { type } = useParams<{ type: string }>();
  const location = useLocation();
  const query = queryString.parse(location.search);
  const history = useHistory();
  const [detail, setDetail] = useState<any>({});
  const [info, setInfo] = useState<any>({});
  const { businessGroup } = useContext(CommonStateContext);
  const [edit, setEdit] = useState(false);
  const [form] = Form.useForm();
  const [alertType, setAlertType] = useState(null);
  const [originData, setOriginData] = useState('');
  const [incidentList, setIncidentList] = useState([]);
  const groupId = businessGroup?.ids as unknown as number;
  const [initIncident, setInitIncident] = useState([]);
  const [searchLoading, setSearchLoading] = useState(false);

  useEffect(() => {
    if (query.id) {
      setEdit(true);
      getDataById(query.id);
    }
  }, [location.search]);

  useEffect(() => {
    templateConfig({ codeList: [1, 2, 3] }).then((res) => {
      setInfo(res);
    });
  }, []);

  useEffect(() => {
    getIncident().then((res) => {
      setInitIncident(res);
      setIncidentList(res);
    });
  }, []);

  const getDataById = (id) => {
    alertTemplateDetail(id).then((res) => {
      setDetail(res);
      form.setFieldsValue({
        templateName: res.templateName,
        remark: res.remark,
        transformRule: res.transformRule,
      });
    });
  };

  const onFinish = (values: any) => {
    if (edit) {
      updatealertTemplate({
        id: query.id,
        editType: 0,
        templateName: values.templateName,
        transformRule: values.transformRule,
        remark: values.remark,
        projectId: groupId,
      }).then((res) => {
        message.success('更新成功');
      });
    } else {
      addAlertTemplate({
        templateName: values.templateName,
        projectId: groupId,
        transformRule: values.transformRule,
        editType: 0,
        remark: values.remark,
      }).then((res) => {
        console.log('res', res);
        message.success('新增成功');
        // 新增成功后，将返回的 id 更新到 URL，使后续保存走更新逻辑
        if (res) {
          setEdit(true);
          history.replace({
            pathname: location.pathname,
            search: queryString.stringify({ ...query, id: res }),
          });
        }
      });
    }
  };

  const mockClick = () => {
    console.log('originData', originData);
    mockNotify({
      transformRule: form.getFieldValue('transformRule'),
      editType: 0,
      transformVal: originData,
    }).then(() => {
      message.success('通知成功');
    });
  };

  const typeChange = (val, option) => {
    console.log('val', val);
    setOriginData(JSON.stringify(option, null, '\t'));
  };

  const getIncident = async (value = '') => {
    let transParam: any = {};
    transParam.startTime = moment().subtract(7, 'days').unix();
    transParam.endTime = moment().unix();
    transParam.title = value;
    transParam.groupIds = [groupId];
    transParam.pageNo = 1;
    transParam.pageSize = 20;
    const data = await getIncidentst(transParam);
    return data?.items;
  };

  const onSearchIncident = async (value) => {
    try {
      if (!value) {
        setIncidentList(initIncident);
        return;
      }
      setSearchLoading(true);
      const data = await getIncident(value);
      setSearchLoading(false);
      setIncidentList(data);
    } catch (err) {
      setIncidentList(initIncident);
      setSearchLoading(false);
    }
  };

  return (
    <PageLayout title={t('通知模板')} showBack>
      <div className={styles.content}>
        <div className={styles.left}>
          <Divider>模板配置</Divider>
          <Form layout='vertical' form={form} onFinish={onFinish}>
            <Form.Item label='模板名称' name='templateName' rules={[{ required: true, message: '请输入模板名称' }]}>
              <Input placeholder='请输入模板名称' />
            </Form.Item>
            {/* <Form.Item label='使用业务组' name='bizGroupIdList' rules={[{ required: true, message: '请选择使用业务组' }]}>
              <Select
                mode='multiple'
                placeholder='请选择使用的业务组'
                allowClear
                fieldNames={{
                  label: 'groupName',
                  value: 'groupId',
                }}
                options={info?.myBusiGroupNamelist}
                loading={searchLoading}
              />
            </Form.Item> */}
            <Form.Item label='备注说明' name='remark'>
              <Input placeholder='备注说明' />
            </Form.Item>
            <Form.Item label='模板脚本' name='transformRule' rules={[{ required: true, message: '请输入模板脚本' }]}>
              <TextArea rows={8} placeholder='请输入模板脚本' />
            </Form.Item>
            <Form.Item>
              <Button type='primary' htmlType='submit'>
                保存
              </Button>
            </Form.Item>
          </Form>
          <Divider>测试模板</Divider>
          <Form layout='vertical'>
            <Form.Item label='告警数据'>
              <Select
                fieldNames={{
                  label: 'title',
                  value: 'incidentId',
                }}
                placeholder='选择告警数据'
                options={incidentList}
                onChange={typeChange}
                onSearch={debounce(onSearchIncident, 500)}
                showSearch
                filterOption={false}
              />
            </Form.Item>
            <Form.Item label='原始数据内容'>
              <TextArea rows={8} value={originData} onChange={(e) => setOriginData(e.target.value)} placeholder='原始数据内容' />
            </Form.Item>
            <Form.Item>
              <Button onClick={mockClick}>模拟通知</Button>
            </Form.Item>
          </Form>
        </div>
        <div className={styles.right}>
          <div className={styles.title}>文档说明</div>
          <ReactMarkdown content={info.templateDosContent}></ReactMarkdown>
        </div>
      </div>
    </PageLayout>
  );
};

export default Index;
