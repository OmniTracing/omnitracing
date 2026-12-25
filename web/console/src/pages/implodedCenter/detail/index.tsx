import { Input, Form, Button, message, Typography } from 'antd';
import React, { useEffect, useState, FC, useRef, useContext } from 'react';
import { getIntegrationDetailApi, addIntegrationApi, updateIntegrationApi, getDocApi } from '@/services/imploded';
import PageLayout from '@/components/pageLayout';
import { useTranslation } from 'react-i18next';
import { useParams, useHistory, useLocation } from 'react-router-dom';
import ReactMarkdown from '@/components/Markdown';
import queryString from 'query-string';
import { CommonStateContext } from '@/App';
import styles from './index.module.less';

const { Paragraph } = Typography;

const Index: FC = () => {
  const { t } = useTranslation('');
  const { type } = useParams<{ type: string }>();
  const location = useLocation();
  const query = queryString.parse(location.search);
  const history = useHistory();
  const [detail, setDetail] = useState<any>({});
  const [info, setInfo] = useState<any>({});
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const [edit, setEdit] = useState(false);
  const [form] = Form.useForm();

  useEffect(() => {
    if (query.id) {
      getDataById(query.id);
    }
  }, [location.search]);

  useEffect(() => {
    getDocApi(type).then((res) => {
      console.log(res);
      setInfo(res);
    });
  }, []);

  const getDataById = (id) => {
    getIntegrationDetailApi(id).then((res) => {
      console.log(res);
      setDetail(res);
      setEdit(true);
      form.setFieldsValue({
        integrationName: res.integrationName,
      });
    });
  };

  const onFinish = (values: any) => {
    if (edit) {
      updateIntegrationApi({
        id: query.id,
        integrationName: values.integrationName,
      }).then((res) => {
        message.success('更新成功');
        history.goBack();
      });
    } else {
      addIntegrationApi({
        groupId,
        datasourceType: info.type,
        integrationName: values.integrationName,
      }).then((res) => {
        message.success('新增成功');
        getDataById(res.id);
        // history.goBack();
      });
    }
  };

  return (
    <PageLayout title={t('集成中心')} showBack>
      <div className={styles.content}>
        <div className={styles.left}>
          <Form layout='vertical' form={form} onFinish={onFinish}>
            <Form.Item label={<span className={styles.title}>集成名称</span>} name='integrationName' rules={[{ required: true, message: '请输入集成名称' }]}>
              <Input placeholder='请输入集成名称' />
            </Form.Item>
            {detail.webhook ? (
              <Form.Item label={<span className={styles.title}>推送地址</span>}>
                <Paragraph copyable={{ text: detail.webhook }}>
                  <span className={styles.break}>{detail.webhook}</span>
                </Paragraph>
              </Form.Item>
            ) : (
              <></>
            )}
            <Form.Item>
              <Button type='primary' htmlType='submit'>
                保存
              </Button>
            </Form.Item>
          </Form>
        </div>
        <div className={styles.right}>
          <div className={styles.title}>文档说明</div>
          <ReactMarkdown content={info.doc}></ReactMarkdown>
        </div>
      </div>
    </PageLayout>
  );
};

export default Index;
