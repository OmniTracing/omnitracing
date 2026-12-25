import React from 'react';
import { Form } from 'antd';
import { useTranslation } from 'react-i18next';
import _ from 'lodash';
import IntervalAndDuration from '@/pages/alertRules/Form/components/IntervalAndDuration';
import { DatasourceCateEnum } from '@/utils/constant';
import Prometheus from './Prometheus';
import { AlertRule as TDengine } from '@/plugins/TDengine';
// @ts-ignore
import PlusAlertRule from 'plus:/parcels/AlertRule';

export default function index({ form }) {
  const { t } = useTranslation('alertRules');

  return (
    <div>
      <div style={{ marginBottom: 10 }}>
        <Form.Item noStyle shouldUpdate={(prevValues, curValues) => !_.isEqual(prevValues.cate, curValues.cate) || !_.isEqual(prevValues.datasource_ids, curValues.datasource_ids)}>
          {(form) => {
            const cate = form.getFieldValue('cate');
            const datasourceValue = form.getFieldValue('datasource_ids');
            if (cate === DatasourceCateEnum.prometheus) {
              return <Prometheus datasourceCate={cate} datasourceValue={datasourceValue} />;
            }
            if (cate === DatasourceCateEnum.tdengine) {
              return <TDengine form={form as any} datasourceValue={datasourceValue} />;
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
    </div>
  );
}
