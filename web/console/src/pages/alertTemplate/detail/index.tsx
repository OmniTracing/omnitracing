import React from 'react';
import { useLocation } from 'react-router-dom';
import queryString from 'query-string';
import Novice from './novice';
import Advanced from './advanced';

function index() {
  const { search } = useLocation();
  const { type } = queryString.parse(search);

  return type === '1' ? <Novice /> : <Advanced />;
}

export default index;
