import React from 'react';
import { useLocation } from 'react-router-dom';
import queryString from 'query-string';
import styles from './index.module.less';

function index() {
  const location = useLocation();
  const query = queryString.parse(location.search);
  const url = decodeURIComponent(query.url as string);

  return <iframe className={styles.iframe} src={url}></iframe>;
}

export default index;
