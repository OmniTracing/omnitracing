import React, { useMemo, useState } from 'react';
import { Tag, Button } from 'antd';
import { BulbOutlined, CheckCircleTwoTone, AimOutlined, FileTextOutlined, ExperimentOutlined } from '@ant-design/icons';
import styles from './AiSummaryPanel.module.less';

/**
 * YAPI 277824 返回结构 data.simplificationSummary
 * 简化诊断报告(结构化字段)
 */
export interface ISimplificationSummary {
  confidence?: string; // 置信度:如 "高" / "中" / "低" 或英文 HIGH/MEDIUM/LOW
  alertDigest?: string; // 告警摘要
  directCause?: string; // 直接原因(整个报告最关键结论)
  keyEvidence?: string[]; // 关键证据列表
  recommendations?: string[]; // 处置建议列表
}

interface IProps {
  /** 结构化的简化诊断报告;为空时组件不渲染任何内容 */
  simplification?: ISimplificationSummary | null;
}

/** 关键证据默认展示条数,超过则折叠 */
const EVIDENCE_COLLAPSE_LIMIT = 5;

/** 置信度显示映射:兼容中文/英文,并返回对应 antd Tag color */
const getConfidenceMeta = (raw?: string): { text: string; color: string } | null => {
  if (!raw) return null;
  const v = String(raw).trim();
  if (!v) return null;
  const upper = v.toUpperCase();
  if (upper === 'HIGH' || v === '高') return { text: '高', color: 'green' };
  if (upper === 'MEDIUM' || upper === 'MID' || v === '中') return { text: '中', color: 'orange' };
  if (upper === 'LOW' || v === '低') return { text: '低', color: 'default' };
  // 未识别的枚举,原样透传(蓝色)
  return { text: v, color: 'blue' };
};

const AiSummaryPanel: React.FC<IProps> = ({ simplification }) => {
  const [evidenceExpanded, setEvidenceExpanded] = useState(false);

  // 判定结构化字段是否有可展示内容(五个字段任一非空即可)
  const hasStructured = useMemo(() => {
    if (!simplification) return false;
    const { confidence, alertDigest, directCause, keyEvidence, recommendations } = simplification;
    return !!(
      (confidence && String(confidence).trim()) ||
      (alertDigest && alertDigest.trim()) ||
      (directCause && directCause.trim()) ||
      (Array.isArray(keyEvidence) && keyEvidence.some((v) => v && v.trim())) ||
      (Array.isArray(recommendations) && recommendations.some((v) => v && v.trim()))
    );
  }, [simplification]);

  // 无结构化内容时不渲染(外层已经不会展示该 tab,这里做双保险)
  if (!hasStructured) return null;

  const { confidence, alertDigest, directCause, keyEvidence = [], recommendations = [] } = simplification || {};
  const confMeta = getConfidenceMeta(confidence);

  // 关键证据折叠:超过 EVIDENCE_COLLAPSE_LIMIT 条时默认只显示前 N 条
  const evidenceList = (keyEvidence || []).filter((v) => v && v.trim());
  const evidenceOverflow = evidenceList.length > EVIDENCE_COLLAPSE_LIMIT;
  const visibleEvidence = evidenceExpanded || !evidenceOverflow ? evidenceList : evidenceList.slice(0, EVIDENCE_COLLAPSE_LIMIT);

  const recommendList = (recommendations || []).filter((v) => v && v.trim());

  return (
    <div className={styles.panel}>
      {/* 头部:标题 + AI置信度 */}
      <div className={styles.panelHeader}>
        <span className={styles.panelHeaderTitle}>
          <BulbOutlined className={styles.panelHeaderIcon} />
          AI 诊断报告
        </span>
        {confMeta && (
          <span className={styles.panelHeaderMeta}>
            AI置信度：<Tag color={confMeta.color}>{confMeta.text}</Tag>
          </span>
        )}
      </div>

      {/* 告警摘要 */}
      {alertDigest && alertDigest.trim() && (
        <section className={styles.section}>
          <div className={styles.sectionTitle}>
            <FileTextOutlined className={styles.sectionIcon} />
            告警摘要
          </div>
          <div className={styles.sectionText}>{alertDigest}</div>
        </section>
      )}

      {/* 直接原因:重点结论,独立高亮卡片 */}
      {directCause && directCause.trim() && (
        <section className={`${styles.section} ${styles.sectionCause}`}>
          <div className={styles.sectionTitle}>
            <AimOutlined className={styles.sectionIcon} />
            直接原因
          </div>
          <div className={styles.causeText}>{directCause}</div>
        </section>
      )}

      {/* 关键证据 */}
      {evidenceList.length > 0 && (
        <section className={styles.section}>
          <div className={styles.sectionTitle}>
            <ExperimentOutlined className={styles.sectionIcon} />
            关键证据
            <span className={styles.sectionCount}>共 {evidenceList.length} 条</span>
          </div>
          <ol className={styles.evidenceList}>
            {visibleEvidence.map((item, idx) => (
              <li key={idx}>{item}</li>
            ))}
          </ol>
          {evidenceOverflow && (
            <Button type='link' size='small' className={styles.moreBtn} onClick={() => setEvidenceExpanded((v) => !v)}>
              {evidenceExpanded ? '收起' : `展开剩余 ${evidenceList.length - EVIDENCE_COLLAPSE_LIMIT} 条`}
            </Button>
          )}
        </section>
      )}

      {/* 处置建议 */}
      {recommendList.length > 0 && (
        <section className={styles.section}>
          <div className={styles.sectionTitle}>
            <CheckCircleTwoTone twoToneColor='#52c41a' className={styles.sectionIcon} />
            处置建议
            <span className={styles.sectionCount}>共 {recommendList.length} 条</span>
          </div>
          <ul className={styles.recommendList}>
            {recommendList.map((item, idx) => (
              <li key={idx}>
                <CheckCircleTwoTone twoToneColor='#52c41a' className={styles.recommendIcon} />
                <span>{item}</span>
              </li>
            ))}
          </ul>
        </section>
      )}
    </div>
  );
};

export default AiSummaryPanel;
