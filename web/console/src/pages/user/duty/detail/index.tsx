import React, { useState, useEffect, useContext, useCallback } from 'react';
import { Button, Calendar, Space, Badge, Popover, Divider, Popconfirm } from 'antd';
import type { Moment } from 'moment';
import { useParams, useHistory } from 'react-router-dom';
import { getDutyRuleApi, deleteDutyRuleApi } from '@/services/duty';
import PageLayout from '@/components/pageLayout';
import { useQuery } from '@/utils';
import AddModal from './AddModal';
import SettingModal from '../components/AddModal';
import styles from './index.module.less';
import moment from 'moment';
import { CommonStateContext } from '@/App';

function index() {
  const { id } = useParams<{ id: string }>();
  const { businessGroup, userList } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const urlQuery = useQuery();
  const history = useHistory();
  const name = urlQuery.get('name');
  const [addOpen, setAddOpen] = useState({
    open: false,
    data: null,
  });
  const [settingData, setSettingData] = useState<any>({
    open: false,
    data: null,
  });
  const [ruleList, setRuleList] = useState([]);

  const getListData = (value: Moment) => {
    const startDate = moment(value).startOf('day').valueOf();
    const endDate = moment(value).endOf('day').valueOf();
    const data = ruleList.filter((item: any) => moment(item.endTime).valueOf() >= startDate && moment(item.startTime).valueOf() <= endDate);
    return data;
  };

  useEffect(() => {
    getDutyData();
  }, [id]);

  const getDutyData = () => {
    getDutyRuleApi({ scheduleId: id }).then((res) => {
      setRuleList(res);
    });
  };

  const dateCellRender = useCallback(
    (value: Moment) => {
      const listData: any = getListData(value);
      if (!listData.length) {
        return null;
      }

      const content = (e) => {
        let start = moment(e.startTime).format('MM-DD HH:mm');
        let end = moment(e.endTime).format('MM-DD HH:mm');
        return (
          <div className={styles.popContent}>
            <div className={styles.time}>
              {start} ~ {end}
            </div>
            <div className={styles.subtitle}>值班人员</div>
            <div className={styles.user}>
              {e.users?.map((item) => (
                <div key={item.id} className={styles.item}>
                  {item.username}
                </div>
              ))}
            </div>
            <Divider></Divider>
            <div>
              <Space split={<Divider type='vertical' />}>
                <Button
                  onClick={() =>
                    setAddOpen({
                      open: true,
                      data: e,
                    })
                  }
                >
                  编辑
                </Button>
                <Popconfirm
                  title='确定删除该条值班规则吗?'
                  onConfirm={() => {
                    deleteDutyRuleApi({ id: e.id }).then(() => {
                      getDutyData();
                    });
                  }}
                  okText='确定'
                  cancelText='取消'
                >
                  <a href='#'>删除</a>
                </Popconfirm>
              </Space>
            </div>
          </div>
        );
      };

      return (
        <div>
          {listData.map((e: any, index) => (
            <Popover key={index} content={() => content(e)} title='值班信息'>
              <div className='events'>
                {e.users?.map((item) => (
                  <div key={item.id}>
                    <Badge color='blue' text={item.username} />
                  </div>
                ))}
              </div>
            </Popover>
          ))}
        </div>
      );
    },
    [ruleList, userList],
  );

  const handleOk = () => {
    setAddOpen({
      open: false,
      data: null,
    });
    getDutyData();
  };

  const handleCancel = () => {
    setAddOpen({
      open: false,
      data: null,
    });
  };

  const onSettingOk = (name: string) => {
    history.replace({
      pathname: `/duty-manage/detail/${id}`,
      search: `?name=${name}`,
    });
    onSettingClose();
  };

  const onSettingClose = () => {
    setSettingData({
      open: false,
      data: null,
    });
  };

  return (
    <PageLayout title='值班详情' showBack backPath='/duty-manage'>
      <div className={styles.page}>
        <div className={styles.wrapper}>
          <div className={styles.header}>
            <div className={styles.left}>{name}</div>
            <div className={styles.right}>
              <Space>
                <Button type='primary' onClick={() => setAddOpen({ open: true, data: null })}>
                  新增规则
                </Button>
                <Button
                  type='primary'
                  onClick={() =>
                    setSettingData({
                      open: true,
                      data: {
                        id,
                        name: name,
                      },
                    })
                  }
                >
                  设置
                </Button>
              </Space>
            </div>
          </div>
          <Calendar dateCellRender={dateCellRender} />
        </div>
      </div>
      <AddModal scheduleId={id} open={addOpen.open} data={addOpen.data} handleOk={handleOk} handleCancel={handleCancel}></AddModal>
      <SettingModal visible={settingData.open} data={settingData.data} onOk={onSettingOk} onClose={onSettingClose}></SettingModal>
    </PageLayout>
  );
}

export default index;
