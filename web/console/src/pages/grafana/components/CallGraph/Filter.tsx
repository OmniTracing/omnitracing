import React, { useEffect, useState, useRef } from 'react';
import { SettingOutlined } from '@ant-design/icons';
import { Button, Select, Popover, Divider, Checkbox, Card } from 'antd';
import { getTraceOption } from '@/services/paasMonitor';
import styles from './Filter.module.less';

interface Iprops {
  onOk: (filter: any) => void;
  onInit: (filter: any) => void;
}

const Filter = ({ onOk, onInit }: Iprops) => {
  const [sortOptions, setSortOptions] = useState([]);
  const [numOptions, setNumOptions] = useState([]);
  const [displayOption, setDisplayOption] = useState<any>({});
  const [open, setOpen] = useState(false);
  const [defaultValue, setDefaultValue] = useState({
    defaultNumOption: '',
    defaultSortOption: '',
  });
  const params = useRef<any>({});

  useEffect(() => {
    getTraceOption().then((res) => {
      console.log('getTraceOption', res);
      setSortOptions(res.dat.sortOptions);
      setNumOptions(res.dat.numOptions);
      res.dat.displayOption[0]?.options?.forEach((e) => {
        e.checked = true;
        e.func = e.defaultFunc;
      });
      setDisplayOption(res.dat.displayOption[0]);
      setDefaultValue({
        defaultNumOption: res.dat.defaultNumOption,
        defaultSortOption: res.dat.defaultSortOption,
      });
      const sort = res.dat.sortOptions.find((e) => e.id === res.dat.defaultSortOption);
      const num = res.dat.numOptions.find((e) => e.id === res.dat.defaultNumOption);
      params.current = {
        sort: { sortBy: sort.sortBy, sortType: sort.sortType },
        num: num.num,
      };
      onInit(params.current);
    });
  }, []);

  const disPlayCheckChange = (e: any, item) => {
    const cloned: any = { ...displayOption };
    cloned.options.forEach((option) => {
      if (option.label === item.label) {
        option.checked = e.target.checked;
      }
    });
    setDisplayOption(cloned);
  };

  const disPlaySelectChange = (e: any, item) => {
    const cloned: any = { ...displayOption };
    cloned.options.forEach((option) => {
      if (option.label === item.label) {
        option.func = e;
      }
    });
    setDisplayOption(cloned);
  };

  const sortChange = (e, option) => {
    const sort = {
      sortBy: option.sortBy,
      sortType: option.sortType,
    };
    params.current.sort = sort;
    setDefaultValue({ ...defaultValue, defaultSortOption: e });
    onOk(params.current);
  };

  const numChange = (e, option) => {
    params.current.num = option.num;
    setDefaultValue({ ...defaultValue, defaultNumOption: e });
    onOk(params.current);
  };

  const okClick = () => {
    const nodeOption: any = [];
    displayOption.options.forEach((e) => {
      if (e.checked) {
        nodeOption.push({ label: e.label, func: e.func });
      }
    });
    params.current.nodeOption = nodeOption;
    onOk(params.current);
    setOpen(false);
  };

  return (
    <div className={`flex flex-row items-center pb-[16px] ${styles.content}`}>
      <div className='flex gap-4'>
        <div className='text-[#7b889c]'>
          展开逻辑：
          <Select style={{ width: 200 }} value={defaultValue.defaultSortOption} options={sortOptions} onChange={sortChange} fieldNames={{ label: 'name', value: 'id' }} />
        </div>
        <div className='text-[#7b889c]'>
          展示数量：
          <Select style={{ width: 120 }} value={defaultValue.defaultNumOption} options={numOptions} onChange={numChange} fieldNames={{ label: 'name', value: 'id' }} />
        </div>
      </div>
      <Popover
        title='展示设置'
        trigger='click'
        overlayClassName='setting-pop'
        placement='bottomRight'
        open={open}
        onOpenChange={(newOpen) => setOpen(newOpen)}
        content={
          <div className='w-[600px]'>
            <div className='px-[10px] pb-[16px]'>
              <div>
                <div className='font-bold pb-[6px]'>{displayOption?.title}</div>
                <div className='pb-[12px]'>{displayOption?.remark}</div>
              </div>
              <div className='flex flex-row flex-wrap gap-8 border border-solid border-gray-300 p-[20px]'>
                {displayOption?.options?.map((item: any) => (
                  <div className='flex items-center'>
                    <Checkbox checked={item.checked} onChange={(e) => disPlayCheckChange(e, item)}>
                      {item.name}
                    </Checkbox>
                    <Select value={item.func} options={item.funcList} onChange={(e) => disPlaySelectChange(e, item)} fieldNames={{ label: 'desc', value: 'func' }}></Select>
                  </div>
                ))}
              </div>
            </div>
            <Divider className={styles.divider} />
            <div className='flex justify-end gap-4 mt-[20px]'>
              <Button onClick={() => setOpen(false)}>取消</Button>
              <Button type='primary' onClick={() => okClick()}>
                确定
              </Button>
            </div>
          </div>
        }
      >
        <Button className='ml-auto' icon={<SettingOutlined />}>
          展示设置
        </Button>
      </Popover>
    </div>
  );
};

export default Filter;
