import React, { useEffect, useState } from 'react';
import TopHeader from './TopHeader';
import Sider from '@/components/menu/SideMenu';
import CustomAi from '@/components/CustomAi';
import { eventBus } from '@/utils/eventBus';

interface Iprops {
  children: React.ReactNode;
}

function index({ children }: Iprops) {
  const [refreshKey, setRefreshKey] = useState(1);

  useEffect(() => {
    // 监听无参数事件
    const refreshEvent = eventBus.on('refresh', () => {
      console.log('refresh');
      setRefreshKey((val) => val + 1);
    });

    return () => {
      refreshEvent();
    };
  }, []);

  return (
    <div className='w-full h-full flex flex-col'>
      <TopHeader />
      <div className='flex h-[calc(100%-50px)]'>
        <Sider />
        <div className='flex-1 h-full overflow-auto' key={refreshKey}>
          {children}
        </div>
      </div>
      <CustomAi />
    </div>
  );
}

export default index;
