import React, { useState, useContext } from 'react';
import { Steps, Button, Form, Alert, message } from 'antd';
import { useHistory, useLocation } from 'react-router-dom';
import PageLayout from '@/components/pageLayout';
import StepTypeAndStack from './steps/StepTypeAndStack';
import StepInfo from './steps/StepInfo';
import StepGuide from './steps/StepGuide';
import StepDone from './steps/StepDone';
import { STEP_TITLES, ServiceType } from './config';
import { submitMonitorObject } from '@/services/trace';
import { CommonStateContext } from '@/App';
import styles from './index.module.less';

interface Info {
  target_id: string;
  alias: string;
  git_url: string;
}

const ApmOnboarding: React.FC = () => {
  const history = useHistory();
  const location = useLocation();
  const { businessGroup } = useContext(CommonStateContext);
  const [current, setCurrent] = useState(0);
  const [serviceType, setServiceType] = useState<ServiceType['key'] | undefined>();
  const [stack, setStack] = useState<string | undefined>();
  const [form] = Form.useForm();
  const [submitting, setSubmitting] = useState(false);
  const [info, setInfo] = useState<Info | null>(null);
  const [moId, setMoId] = useState<string>('');

  const returnTo = new URLSearchParams(location.search).get('returnTo') || '/frontend-monitor/apm';
  const goBackToApm = () => history.push(returnTo);

  const handleReset = () => {
    setCurrent(0);
    setServiceType(undefined);
    setStack(undefined);
    setInfo(null);
    setMoId('');
    form.resetFields();
  };

  const handleServiceTypeChange = (key: ServiceType['key']) => {
    // 服务类型切换时清空已选技术栈
    if (key !== serviceType) {
      setStack(undefined);
    }
    setServiceType(key);
  };

  const handleNext = async () => {
    // Step1 合并校验：服务类型 + 技术栈
    if (current === 0) {
      if (!serviceType) {
        message.warning('请选择服务类型');
        return;
      }
      if (!stack) {
        message.warning('请选择技术栈');
        return;
      }
      setCurrent(1);
      return;
    }
    // Step2：提交表单，调用 mock 拿 appId/token
    if (current === 1) {
      try {
        const values = await form.validateFields();
        setSubmitting(true);
        const resp = await submitMonitorObject({
          target_type: serviceType,
          language: stack,
          alias: values.alias,
          target_id: values.target_id,
          git_url: values.git_url,
          project_id: businessGroup?.id,
        });
        setInfo({
          alias: values.alias,
          target_id: values.target_id,
          git_url: values.git_url,
        });
        setCurrent(2);
      } catch (e: any) {
        if (e?.errorFields) {
          // form 校验失败，AntD 已提示
          return;
        }
        message.error('提交失败，请重试');
      } finally {
        setSubmitting(false);
      }
      return;
    }
    // Step3 -> Step4（接入指引 -> 完成）
    if (current === 2) {
      setCurrent(3);
      return;
    }
  };

  const handlePrev = () => {
    if (current === 0) return;
    // 从 Step4/Step5 回到 Step3 时，允许重新提交
    setCurrent(current - 1);
  };

  const renderStep = () => {
    switch (current) {
      case 0:
        return (
          <StepTypeAndStack
            serviceType={serviceType}
            stack={stack}
            onServiceTypeChange={handleServiceTypeChange}
            onStackChange={setStack}
            onNext={() => setCurrent(1)}
          />
        );
      case 1:
        return <StepInfo form={form} />;
      case 2:
        return info ? <StepGuide stack={stack!} serviceType={serviceType} info={info} /> : <Alert type='warning' message='数据缺失，请返回上一步' />;
      case 3:
        return <StepDone onFinish={handleReset} onBackToList={goBackToApm} />;
      default:
        return null;
    }
  };

  const renderFooter = () => {
    // Step4（完成）有自己的操作按钮
    if (current === 3) return null;
    return (
      <div className={styles.stepFooter}>
        {current > 0 && <Button onClick={handlePrev}>上一步</Button>}
        <Button type='primary' loading={submitting} onClick={handleNext}>
          {current === 1 ? '提交并生成接入信息' : current === 2 ? '下一步：完成' : '下一步'}
        </Button>
      </div>
    );
  };

  return (
    <PageLayout title='新监控对象' showBack>
      <div className={styles.wrap}>
        <div className={styles.stepsBar}>
          <Steps current={current} items={STEP_TITLES.map((t) => ({ title: t }))} />
        </div>
        <div className={styles.stepBody}>{renderStep()}</div>
        {renderFooter()}
      </div>
    </PageLayout>
  );
};

export default ApmOnboarding;
