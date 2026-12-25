import { CommonStateContext } from '@/App';
import { getFlappingRule, updateFlappingRule } from '@/services/alertSuppression';
import { QuestionCircleOutlined } from '@ant-design/icons';
import { useRequest } from 'ahooks';
import { Button, Card, Form, Input, Space, Tag, Tooltip } from 'antd';
import React, { FC, useContext } from 'react';

const EditForm: FC<{
  onCancel?: () => void;
  submitSuccess?: () => void;
  initValue: any;
  groupId: number;
}> = ({ onCancel, submitSuccess, groupId, initValue }) => {
  return (
    <Form
      initialValues={initValue}
      onFinish={async (values) => {
        await updateFlappingRule({
          groupId,
          ...values,
        });
        submitSuccess?.();
      }}
    >
      <div className='flex items-start p-4 pb-0'>
        <Form.Item
          name='inMinutes'
          rules={[
            {
              required: true,
              message: '请输入数字',
            },
          ]}
        >
          <Input
            type='number'
            style={{
              maxWidth: '60px',
            }}
            size='small'
          ></Input>
        </Form.Item>
        <span className='px-1 pt-1.5'>分钟内，相同的故障发生</span>
        <Form.Item
          name='maxChanges'
          rules={[
            {
              required: true,
              message: '请输入数字',
            },
          ]}
        >
          <Input
            type='number'
            style={{
              maxWidth: '60px',
            }}
            size='small'
          ></Input>
        </Form.Item>
        <span className='px-1 pt-1.5'>次及以上则进入抖动状态，未来</span>
        <Form.Item
          name='muteMinutes'
          rules={[
            {
              required: true,
              message: '请输入数字',
            },
          ]}
        >
          <Input
            type='number'
            style={{
              maxWidth: '60px',
            }}
            size='small'
          ></Input>
        </Form.Item>
        <span className='px-1 pt-1.5'>分钟内不再发送新的故障通知</span>

        <Button type='primary' size='small' htmlType='submit' className='ml-2 mt-1.5'>
          保存
        </Button>
        <Button
          className='ml-2 mt-1.5'
          size='small'
          onClick={() => {
            onCancel?.();
          }}
        >
          取消
        </Button>
      </div>
    </Form>
  );
};

// 故障收敛组件
const Convergence: FC = () => {
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const [isEdit, setIsEdit] = React.useState(false);
  const { data, run } = useRequest(() => getFlappingRule(groupId));

  return (
    <div>
      <Card>
        {isEdit ? (
          <EditForm
            groupId={groupId}
            initValue={data}
            submitSuccess={() => {
              run();
              setIsEdit(false);
            }}
            onCancel={() => {
              setIsEdit(false);
            }}
          ></EditForm>
        ) : (
          <Space>
            <span>{data?.inMinutes}</span>
            分钟内，相同的故障发生
            <span>{data?.maxChanges}</span>
            次及以上则进入抖动状态，未来
            <span>{data?.muteMinutes}</span>
            分钟内不再发送新的故障通知
            <Button
              type='primary'
              size='small'
              onClick={() => {
                setIsEdit(!isEdit);
              }}
            >
              编辑
            </Button>
          </Space>
        )}
      </Card>
    </div>
  );
};

export default Convergence;
