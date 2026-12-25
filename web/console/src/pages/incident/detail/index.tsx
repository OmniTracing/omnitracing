import React from 'react';
import PageLayout from '@/components/pageLayout';
import Content from '../components/Content';
import { Link, useHistory, useLocation } from 'react-router-dom';
import queryString from 'query-string';
import { useTranslation } from 'react-i18next';
import styles from './index.module.less';
import '../locale';

export default function index() {
  const location = useLocation();
  const { incidentid } = queryString.parse(location.search);
  const { t } = useTranslation('incident');

  return (
    <PageLayout title={t('detailTitle')} showBack backPath='/incident'>
      <div>
        <div className={styles.container}>{incidentid && <Content incidentId={incidentid}></Content>}</div>
      </div>
    </PageLayout>
  );
}
