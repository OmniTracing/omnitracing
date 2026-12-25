import { Button, Form, message, Modal, Table, Select, Input, Steps } from 'antd';
import React, { useEffect, useState, useRef } from 'react';
import { addPaasInstanceApi } from '@/services/paasMonitor';
import Step1 from './Step1';
import Step2 from './Step2';
import Step3 from './Step3';

interface IProps {
  open: boolean;
  onCancel: () => void;
  onOk: () => void;
  groupId: number;
  typeArr: any;
  namespace: string;
}

export default (props: IProps) => {
  const { open, groupId, typeArr, onOk, onCancel, namespace } = props;
  const [currentStep, setCurrentStep] = useState(0);
  const [dataSource, setDataSource] = useState([]);
  const [appInfo, setAppInfo] = useState({
    secretId: '',
    secretKey: '',
  });
  const [type, setType] = useState('');
  const step1 = useRef<any>();
  const step2 = useRef<any>();
  const step3 = useRef<any>();

  const addInstace = (selectData) => {
    const region = selectData[0]?.region;
    const instances = selectData.map((e) => {
      return {
        instanceId: e.instanceId,
        services: e.serviceList,
      };
    });
    addPaasInstanceApi({
      groupId: groupId,
      instances,
      env: namespace,
      secretId: appInfo.secretId,
      secretKey: appInfo.secretKey,
      type,
      region,
    })
      .then(() => {
        message.success('添加成功');
        onOk();
      })
      .catch(() => {
        message.error('添加失败');
      });
  };

  const steps = [
    {
      title: '填写秘钥信息',
    },
    {
      title: '选择PAAS实例',
    },
    {
      title: '关联应用',
    },
  ];

  const prev = () => {
    setCurrentStep(currentStep - 1);
  };

  const next = () => {
    if (currentStep === 0) {
      step1.current?.next().then((res) => {
        setAppInfo(res);
        setCurrentStep(currentStep + 1);
      });
    }
    if (currentStep === 1) {
      const data = step2.current?.next();
      if (!data?.selectedRows?.length) {
        message.error('请选择实例');
        return;
      }
      setDataSource(data?.selectedRows);
      setType(data?.query?.type);
      setCurrentStep(currentStep + 1);
    }
    if (currentStep === 2) {
      const selectData = step3.current?.next();
      addInstace(selectData);
    }
  };

  return (
    <Modal
      title='选择实例'
      width={1000}
      open={open}
      onCancel={onCancel}
      footer={[
        <Button onClick={onCancel}>取消</Button>,
        currentStep > 0 && (
          <Button key='prev' onClick={prev}>
            上一步
          </Button>
        ),
        <Button key='next' type='primary' onClick={next}>
          {currentStep === steps.length - 1 ? '提交' : '下一步'}
        </Button>,
      ]}
      destroyOnClose
    >
      <Steps current={currentStep} items={steps}></Steps>
      <div>
        <div style={{ display: currentStep === 0 ? 'block' : 'none' }}>
          <Step1 ref={step1} />
        </div>
        <div style={{ display: currentStep === 1 ? 'block' : 'none' }}>
          <Step2 ref={step2} open={open} groupId={groupId} typeArr={typeArr} appInfo={appInfo} namespace={namespace} />
        </div>
        <div style={{ display: currentStep === 2 ? 'block' : 'none' }}>
          <Step3 ref={step3} dataSource={dataSource} namespace={namespace} groupId={groupId} />
        </div>
      </div>
    </Modal>
  );
};
