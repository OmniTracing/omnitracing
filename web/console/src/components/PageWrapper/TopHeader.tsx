/*
 * Copyright 2022 Nightingale Team
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */
import React, { ReactNode, useContext, useMemo, useState, useEffect } from 'react';
import { useHistory, Link } from 'react-router-dom';
import Icon, { RollbackOutlined } from '@ant-design/icons';
import { useTranslation } from 'react-i18next';
import { Menu, Dropdown, Space, Drawer, Popover } from 'antd';
import { DownOutlined } from '@ant-design/icons';
import { Logout } from '@/services/login';
import AdvancedWrap, { License } from '@/components/AdvancedWrap';
import { CommonStateContext } from '@/App';
import SideMenuColorSetting, { getSideMenuBgColor } from '@/components/pageLayout/SideMenuColorSetting';
import { AccessTokenKey } from '@/utils/constant';
import BusinessGroup from '@/components/BusinessGroup';
import FilterHeader from '@/components/FilterHeader';
import Logo from '@/components/menu/SideMenu/Header';
import { updateLocalStorageKey } from '@/utils';
import ChatAi from '@/components/ChatAi';
import RHAvatar from '@/components/Avatar';
import styles from './TopHeader.module.less';

interface IPageLayoutProps {
  icon?: ReactNode;
  title?: String | JSX.Element;
  children?: ReactNode;
  introIcon?: ReactNode;
  rightArea?: ReactNode;
  customArea?: ReactNode;
  showBack?: Boolean;
  backPath?: string;
  docFn?: Function;
}

const i18nMap = {
  zh_CN: '简体',
  zh_HK: '繁體',
  en_US: 'En',
};

const getNameSpace = () => {
  const traceHeader = localStorage.getItem('traceHeader');
  let namespace = 'prod';
  if (traceHeader) {
    const store = JSON.parse(traceHeader);
    if (store?.namespace) {
      namespace = store.namespace;
    }
  }
  // 默认值计算
  return namespace;
};

const PageLayout: React.FC<IPageLayoutProps> = ({ icon, title, rightArea, introIcon, children, customArea, showBack, backPath, docFn }) => {
  const { t, i18n } = useTranslation('pageLayout');
  const history = useHistory();
  const { profile, siteInfo, businessGroup, busiGroups, sideMenuBgMode } = useContext(CommonStateContext);
  const sideMenuBgColor = getSideMenuBgColor(sideMenuBgMode as any);
  const embed = localStorage.getItem('embed') === '1' && window.self !== window.top;
  const [curLanguage, setCurLanguage] = useState(i18nMap[i18n.language] || '中文');
  const [themeVisible, setThemeVisible] = useState(false);
  const [namespace, setNamespace] = useState(getNameSpace);
  const [groupOpen, setGroupOpen] = useState(false);

  useEffect(() => {
    setCurLanguage(i18nMap[i18n.language] || '中文');
  }, [i18n.language]);

  const groupName = useMemo(() => {
    const cur = busiGroups?.filter((e) => e.id === businessGroup.id);
    if (cur?.length) {
      return cur[0].name;
    } else {
      return '';
    }
  }, [businessGroup, busiGroups]);

  const itemClick = ({ key }) => {
    updateLocalStorageKey('traceHeader', 'namespace', key);
    setNamespace(key);
  };

  const menu = (
    <Menu>
      <Menu.Item
        onClick={() => {
          history.push('/account/profile/info');
        }}
      >
        {t('profile')}
      </Menu.Item>
      {import.meta.env.VITE_IS_ENT !== 'true' && (
        <Menu.Item
          onClick={() => {
            setThemeVisible(true);
          }}
        >
          {t('themeSetting')}
        </Menu.Item>
      )}
    </Menu>
  );

  const hideGroup = () => {
    setGroupOpen(false);
  };

  const handleOpenChange = (newOpen: boolean) => {
    setGroupOpen(newOpen);
  };

  return (
    <div className={styles['page-header-wrapper']}>
      <div className={styles['page-top-header']}>
        <div className={styles['page-header-content']}>
          <div className={styles['page-header-left-area']}>
            <Logo sideMenuBgMode={sideMenuBgMode} collapsed={false} collapsedHover={false} />
            <div className={styles['page-header-title']}>
              <Popover content={<BusinessGroup hide={hideGroup} />} trigger='click' onOpenChange={handleOpenChange} open={groupOpen}>
                <div className={styles['groupName']}>
                  {groupName}
                  <DownOutlined style={{ color: '#fff', marginLeft: '6px', fontSize: '12px' }} />
                </div>
              </Popover>
            </div>
          </div>

          <div className={styles['page-header-right-area']}>
            <ChatAi />
            <div style={{ marginRight: '16px' }}>
              <FilterHeader />
            </div>

            {rightArea}

            <Dropdown overlay={menu} trigger={['click']}>
              <span className={styles['avator']} style={{ cursor: 'pointer' }}>
                <RHAvatar src={profile?.portrait} username={profile?.nickname || profile?.username} showName={false} />
                <span className={styles['display-name']}>{profile?.nickname || profile?.username}</span>
                <DownOutlined />
              </span>
            </Dropdown>
          </div>
        </div>
      </div>
    </div>
  );
};

export default PageLayout;
