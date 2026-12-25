import React from 'react';
import StrategyList from '../StrategyList';

function index() {
  console.log('default');
  return (
    <div>
      <StrategyList scope='default' />
    </div>
  );
}

export default index;
