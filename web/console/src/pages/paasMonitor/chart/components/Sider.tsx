import React, { useState, useEffect, useContext, useMemo } from 'react';
import { getMetricsMap } from '@/services/paasMonitor';
import styles from './Sider.module.less';

interface Iprops {
  type: string;
  config: any;
  setActiveChart: (val) => void;
}

function Sider(props: Iprops) {
  const { type, config, setActiveChart } = props;
  const [active, setActive] = useState<any>({});

  useEffect(() => {
    console.log('type', type);
  }, [type]);

  const siderconfig = useMemo(() => {
    console.log(
      'siderconfig',
      config,
      type,
      config.filter((e: any) => e.paasType === type),
    );
    let sider = [];
    if (config) {
      config.forEach((e: any) => {
        if (e.paasType === type) {
          sider = e.metricMapList;
        }
      });
    }
    return sider;
  }, [type, config]);

  const siderClick = (e) => {
    setActive(e);
    setActiveChart(e);
  };

  return (
    <div className={styles.sider}>
      {siderconfig?.map((e: any) => (
        <div key={e.metricType}>
          <div className={styles.menuItem}>{e.metricType}</div>
          <div className={styles.menuItemSub}>
            {e?.metricList?.map((e) => (
              <div onClick={() => siderClick(e)} className={active.metricName === e.metricName ? styles.active : ''}>
                {e.metricCname}
              </div>
            ))}
          </div>
        </div>
      ))}
    </div>
  );
}

export default Sider;
