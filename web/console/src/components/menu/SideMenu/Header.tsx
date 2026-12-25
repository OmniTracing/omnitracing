import React, { useContext } from 'react';
import { cn } from '@/components/menu/SideMenu/utils';
import { CommonStateContext } from '@/App';
import { useHistory } from 'react-router-dom';

interface Props {
  collapsed: boolean;
  collapsedHover: boolean;
  sideMenuBgMode: string;
}

const getLogoSrc = (collapsed: boolean, sideMenuBgMode: string, siteInfo?: any) => {
  if (!collapsed) {
    if (sideMenuBgMode === 'light') {
      return siteInfo?.menu_big_logo_url || '/image/logo4.png';
    }
    return siteInfo?.menu_big_logo_url || '/image/logo4.png';
  }
  if (sideMenuBgMode === 'light') {
    return siteInfo?.menu_small_logo_url || '/image/logo4.png';
  }
  return siteInfo?.menu_small_logo_url || '/image/logo4.png';
};

export default function SideMenuHeader(props: Props) {
  const { collapsed, collapsedHover, sideMenuBgMode } = props;
  const { siteInfo } = useContext(CommonStateContext);
  const history = useHistory();

  return (
    <div
      style={{ display: 'flex', alignItems: 'center', cursor: 'pointer' }}
      onClick={() => {
        history.push('/');
      }}
      className={cn('relative shrink-0 overflow-hidden transition-spacing')}
    >
      <img
        src={getLogoSrc(false, sideMenuBgMode, siteInfo)}
        width={34}
        height={34}
        className='max-w-[120px] rounded-[50%] overflow-hidden'
        // style={{
        //   display: !collapsed || collapsedHover ? 'block' : 'none',
        // }}
      />
      <div style={{ fontSize: '20px', fontWeight: '500', display: !collapsed || collapsedHover ? 'inline-block' : 'none', margin: '0px 0 0 4px' }}>OmniTracing</div>
    </div>
  );
}
