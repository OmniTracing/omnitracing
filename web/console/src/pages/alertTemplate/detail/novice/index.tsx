import React, { useEffect, useState, FC, useContext } from 'react';
import { Form, Input, Select, Button, message, Divider } from 'antd';
import { PlusOutlined, MinusCircleOutlined, HolderOutlined } from '@ant-design/icons';
import { DndContext, closestCenter, PointerSensor, useSensor, useSensors, DragEndEvent } from '@dnd-kit/core';
import { SortableContext, useSortable, verticalListSortingStrategy, arrayMove } from '@dnd-kit/sortable';
import { CSS } from '@dnd-kit/utilities';
import { useLocation, useHistory } from 'react-router-dom';
import queryString from 'query-string';
import { getTemplateProperties, alertTemplateDetail, addAlertTemplate, updatealertTemplate, getIncidentst, mockNotify } from '@/services/alert';
import PageLayout from '@/components/pageLayout';
import { CommonStateContext } from '@/App';
import { debounce } from 'lodash';
import moment from 'moment';
import { useQuery } from '@/utils';
import styles from './index.module.less';

const { TextArea } = Input;

const Novice: FC = () => {
  const location = useLocation();
  const history = useHistory();
  const query = queryString.parse(location.search);
  const [form] = Form.useForm();
  const [innerVariables, setInnerVariables] = useState<{ label: string; value: string }[]>([]);
  const [colorOptions, setColorOptions] = useState([]);
  const [edit, setEdit] = useState(false);
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const [originData, setOriginData] = useState('');
  const [incidentList, setIncidentList] = useState([]);
  const [initIncident, setInitIncident] = useState([]);
  const [searchLoading, setSearchLoading] = useState(false);
  const urlQuery = useQuery();
  const type = urlQuery.get('type');

  // 实时获取 fields 用于右侧预览
  const fields: { labelKey?: string; labelValue?: string; color?: string }[] = Form.useWatch('fields', form) || [];
  const templateName = Form.useWatch('templateName', form);

  useEffect(() => {
    getIncident().then((res) => {
      setInitIncident(res);
      setIncidentList(res);
    });
  }, []);

  const getIncident = async (value = '') => {
    let transParam: any = {};
    transParam.startTime = moment().subtract(7, 'days').unix();
    transParam.endTime = moment().unix();
    transParam.title = value;
    transParam.groupIds = [groupId];
    transParam.pageNo = 1;
    transParam.pageSize = 20;
    const data = await getIncidentst(transParam);
    return data?.items;
  };

  const onSearchIncident = async (value) => {
    try {
      if (!value) {
        setIncidentList(initIncident);
        return;
      }
      setSearchLoading(true);
      const data = await getIncident(value);
      setSearchLoading(false);
      setIncidentList(data);
    } catch (err) {
      setIncidentList(initIncident);
      setSearchLoading(false);
    }
  };

  const typeChange = (val, option) => {
    console.log('val', val);
    setOriginData(JSON.stringify(option, null, '\t'));
  };

  const mockClick = () => {
    console.log('originData', originData);
    mockNotify({
      templateName: templateName,
      transformVal: originData,
      editType: 1,
      visualizationReq: {
        editItemReqVOList: form.getFieldValue('fields'),
      },
    }).then(() => {
      message.success('通知成功');
    });
  };

  // 编辑时回填数据
  useEffect(() => {
    getTemplateProperties().then((res) => {
      setInnerVariables(res?.innerVariables || []);
      setColorOptions(res?.colors || []);
      const fields = (res?.variables || []).map((item) => ({
        labelKey: item.key,
        labelValue: item.selectionItemVO.value,
        color: item.color,
      }));

      if (!query.id) {
        form.setFieldsValue({ fields });
      }
    });
    if (query.id) {
      setEdit(true);
      alertTemplateDetail(query.id).then((res) => {
        console.log('res', res);
        let variables = res.alertTemplateVisualizationRespVO.variables;
        variables = variables.map((item) => ({
          labelKey: item.key,
          labelValue: item.selectionItemVO.value,
          color: item.color,
        }));
        form.setFieldsValue({
          templateName: res.templateName,
          remark: res.remark,
          fields: variables || [],
        });
      });
    }
  }, [location.search]);

  const onFinish = (values: any) => {
    if (!values.fields || values.fields.length === 0) {
      message.error('请配置模板内容');
      return;
    }
    const payload = {
      templateName: values.templateName,
      editType: type,
      visualizationReq: {
        editItemReqVOList: values.fields || [],
      },
      remark: values.remark,
      projectId: groupId,
    };
    if (edit) {
      updatealertTemplate({ id: query.id, ...payload }).then(() => {
        message.success('更新成功');
      });
    } else {
      addAlertTemplate(payload).then((res) => {
        message.success('新增成功');
        // 新增成功后，将返回的 id 更新到 URL，使后续保存走更新逻辑
        if (res) {
          setEdit(true);
          history.replace({
            pathname: location.pathname,
            search: queryString.stringify({ ...query, id: res }),
          });
        }
      });
    }
  };

  // dnd-kit sensors
  const sensors = useSensors(useSensor(PointerSensor, { activationConstraint: { distance: 5 } }));

  const handleDragEnd = (event: DragEndEvent) => {
    const { active, over } = event;
    if (!over || active.id === over.id) return;
    const currentFields = form.getFieldValue('fields') || [];
    const oldIndex = currentFields.findIndex((_: any, i: number) => String(i) === String(active.id));
    const newIndex = currentFields.findIndex((_: any, i: number) => String(i) === String(over.id));
    if (oldIndex !== -1 && newIndex !== -1) {
      form.setFieldsValue({ fields: arrayMove(currentFields, oldIndex, newIndex) });
    }
  };

  return (
    <PageLayout title='通知模板' showBack>
      <div className={styles.content}>
        {/* 左侧配置 */}
        <div className={styles.left}>
          <Divider>模板配置</Divider>
          <Form form={form} onFinish={onFinish} layout='vertical'>
            {/* 模板名称 */}
            <Form.Item label='模板名称' name='templateName' rules={[{ required: true, message: '请输入模板名称' }]} className={styles.templateName}>
              <Input placeholder='请输入模板名称' />
            </Form.Item>

            <Form.Item label='备注说明' name='remark'>
              <Input placeholder='备注说明' />
            </Form.Item>

            {/* 模板内容 */}
            <Form.Item label='模板内容' required>
              <Form.List
                name='fields'
                rules={[
                  {
                    validator: async (_, names) => {
                      console.log('names', names);
                      if (!names || names.length < 1) {
                        return Promise.reject(new Error('请配置模版内容'));
                      }
                    },
                  },
                ]}
              >
                {(fieldList, { add, remove }) => (
                  <>
                    <DndContext sensors={sensors} collisionDetection={closestCenter} onDragEnd={handleDragEnd}>
                      <SortableContext items={fieldList.map((f) => String(f.name))} strategy={verticalListSortingStrategy}>
                        {fieldList.map(({ key, name, ...restField }) => (
                          <SortableFieldRow
                            key={key}
                            id={String(name)}
                            name={name}
                            restField={restField}
                            innerVariables={innerVariables}
                            colorOptions={colorOptions}
                            onRemove={() => remove(name)}
                            styles={styles}
                          />
                        ))}
                      </SortableContext>
                    </DndContext>

                    <Button type='dashed' icon={<PlusOutlined />} onClick={() => add()} className={styles.addBtn}></Button>
                  </>
                )}
              </Form.List>
            </Form.Item>

            <div className={styles.saveBtn}>
              <Button type='primary' htmlType='submit'>
                保 存
              </Button>
            </div>
          </Form>
          <Divider>测试模板</Divider>
          <Form layout='vertical'>
            <Form.Item label='告警数据'>
              <Select
                fieldNames={{
                  label: 'title',
                  value: 'incidentId',
                }}
                placeholder='选择告警数据'
                options={incidentList}
                onChange={typeChange}
                onSearch={debounce(onSearchIncident, 500)}
                showSearch
                filterOption={false}
              />
            </Form.Item>
            <Form.Item label='原始数据内容'>
              <TextArea rows={8} value={originData} onChange={(e) => setOriginData(e.target.value)} placeholder='原始数据内容' />
            </Form.Item>
            <Form.Item>
              <Button onClick={mockClick}>模拟通知</Button>
            </Form.Item>
          </Form>
        </div>

        {/* 右侧预览 */}
        <div className={styles.right}>
          <Divider>效果预览</Divider>
          <div className={styles.previewCard}>
            <div className={styles.cardHeader}>{templateName}</div>
            <div className={styles.cardContent}>
              {fields.map((field, idx) => (
                <div key={idx} className={styles.previewItem}>
                  {field?.labelKey && <span className={styles.previewLabel}>{field.labelKey}：</span>}
                  {field?.labelValue && <span style={{ color: field.color || 'inherit' }}>{field.labelValue}</span>}
                </div>
              ))}
            </div>
            <div className={styles.buttonGroup}>
              <div className={styles.actionBtn}>认领</div>
              <div className={styles.actionBtn}>屏蔽半小时</div>
              <div className={styles.actionBtn}>屏蔽1小时</div>
              <div className={styles.actionBtn}>屏蔽2小时</div>
              <div className={styles.actionBtn}>关闭</div>
            </div>
          </div>
        </div>
      </div>
    </PageLayout>
  );
};

// 可拖拽的字段行
interface SortableFieldRowProps {
  id: string;
  name: number;
  restField: any;
  innerVariables: { label: string; value: string }[];
  colorOptions: any[];
  onRemove: () => void;
  styles: any;
}

const SortableFieldRow: FC<SortableFieldRowProps> = ({ id, name, restField, innerVariables, colorOptions, onRemove, styles }) => {
  const { attributes, listeners, setNodeRef, transform, transition, isDragging } = useSortable({ id });
  const style: React.CSSProperties = {
    transform: CSS.Transform.toString(transform),
    transition,
    opacity: isDragging ? 0.5 : 1,
  };

  return (
    <div ref={setNodeRef} style={style} className={styles.fieldRow}>
      {/* 拖拽把手 */}
      <HolderOutlined className={styles.dragHandle} {...attributes} {...listeners} />

      {/* 字段名 */}
      <Form.Item
        {...restField}
        name={[name, 'labelKey']}
        className={styles.fieldName}
        style={{ marginBottom: 0 }}
        rules={[{ required: true, message: '请输入字段名' }]}
      >
        <Input placeholder='请输入字段名' />
      </Form.Item>

      {/* 字段值 */}
      <Form.Item
        {...restField}
        name={[name, 'labelValue']}
        className={styles.fieldValue}
        style={{ marginBottom: 0 }}
        rules={[{ required: true, message: '请选择字段值' }]}
      >
        <Select placeholder='请选择字段值' options={innerVariables} allowClear showSearch />
      </Form.Item>

      {/* 颜色 */}
      <Form.Item
        {...restField}
        name={[name, 'color']}
        rules={[{ required: true, message: '请选择颜色' }]}
        className={styles.fieldColor}
        style={{ marginBottom: 0 }}
      >
        <Select placeholder='颜色' options={colorOptions} allowClear />
      </Form.Item>

      {/* 删除按钮 */}
      <MinusCircleOutlined className={styles.deleteBtn} onClick={onRemove} />
    </div>
  );
};

export default Novice;
