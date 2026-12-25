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

import React from 'react';
import { Form } from 'antd';
import { useTranslation } from 'react-i18next';
import _ from 'lodash';
import IntervalAndDuration from '@/pages/alertRules/Form/components/IntervalAndDuration';
import AdvancedSettings from './AdvancedSettings';
import Loki from './Loki';

// @ts-ignore
import PlusAlertRule from 'plus:/parcels/AlertRule';

export default function index({ form }) {
  const { t } = useTranslation('alertRules');
  const prod = Form.useWatch('prod');
  const cate = Form.useWatch('cate');

  return (
    <div>
      <div style={{ marginBottom: 10 }}>
        <Form.Item noStyle shouldUpdate={(prevValues, curValues) => !_.isEqual(prevValues.cate, curValues.cate) || !_.isEqual(prevValues.datasource_ids, curValues.datasource_ids)}>
          {(form) => {
            const cate = form.getFieldValue('cate');
            let datasourceValue = form.getFieldValue('datasource_ids');
            datasourceValue = _.isArray(datasourceValue) ? datasourceValue[0] : datasourceValue;
            if (cate === 'loki') {
              return <Loki datasourceCate={cate} datasourceValue={datasourceValue} />;
            }
            return <PlusAlertRule cate={cate} form={form} datasourceValue={datasourceValue} />;
          }}
        </Form.Item>
      </div>

      <IntervalAndDuration
        intervalTip={(num) => {
          return t('datasource:es.alert.prom_eval_interval_tip', { num });
        }}
        durationTip={(num) => {
          return t('datasource:es.alert.prom_for_duration_tip', { num });
        }}
      />
      {cate !== 'loki' && <AdvancedSettings />}
    </div>
  );
}
