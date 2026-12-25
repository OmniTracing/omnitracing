import React, { useContext, useEffect } from 'react';
import { Modal, Form, DatePicker, Select } from 'antd';
import { CommonStateContext } from '@/App';
import { addDutyRuleApi, updateDutyRuleApi } from '@/services/duty';
import moment from 'moment';
import _ from 'lodash';

interface AddModalProps {
  open: boolean;
  handleOk: () => void;
  handleCancel: () => void;
  data: any;
  scheduleId: string;
}

function AddModal(props: AddModalProps) {
  const { open, data, handleOk, handleCancel, scheduleId } = props;
  const { businessGroup, userList } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const [form] = Form.useForm();

  useEffect(() => {
    if (open && data) {
      console.log(data);
      let clone = _.cloneDeep(data);
      clone.startTime = moment(clone.startTime);
      clone.endTime = moment(clone.endTime);
      form.setFieldsValue(clone);
    }
  }, [open, data]);

  const onFinish = () => {
    form.validateFields().then((values) => {
      let params: any = {
        startTime: moment(values.startTime).format('YYYY-MM-DD HH:mm'),
        endTime: moment(values.endTime).format('YYYY-MM-DD HH:mm'),
        userIds: values.userIds,
        groupId,
        scheduleId,
      };
      if (data) {
        params.id = data.id;
      }
      const Api = data ? updateDutyRuleApi : addDutyRuleApi;
      Api(params).then(() => {
        handleOk();
      });
    });
  };

  return (
    <Modal zIndex={1040} title={data ? '编辑' : '新建'} open={open} onOk={onFinish} destroyOnClose={true} onCancel={handleCancel}>
      <Form form={form} preserve={false}>
        <Form.Item
          name='startTime'
          label='开始时间'
          rules={[
            {
              required: true,
              message: '请选择开始时间',
            },
          ]}
        >
          <DatePicker showTime={{ format: 'HH:mm' }} format='YYYY-MM-DD HH:mm' />
        </Form.Item>
        <Form.Item
          name='endTime'
          label='结束时间'
          rules={[
            {
              required: true,
              message: '请选择结束时间',
            },
          ]}
        >
          <DatePicker showTime={{ format: 'HH:mm' }} format='YYYY-MM-DD HH:mm' />
        </Form.Item>
        <Form.Item
          name='userIds'
          label='值班人员'
          rules={[
            {
              required: true,
              message: '请选择值班人员',
            },
          ]}
        >
          <Select
            showSearch
            mode='multiple'
            placeholder='请选择人员'
            filterOption={(input, option: any) => (option?.username ?? '').toLowerCase().includes(input.toLowerCase())}
            options={userList}
            fieldNames={{ label: 'username', value: 'id' }}
          />
        </Form.Item>
      </Form>
    </Modal>
  );
}

export default AddModal;
