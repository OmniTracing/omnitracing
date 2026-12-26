import * as React from 'react';
import { useHistory } from 'react-router-dom';
import { CheckCircle2, ChevronDown, ChevronUp, Crosshair, FileText, FlaskConical, Sparkles } from 'lucide-react';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Separator } from '@/components/ui/separator';
import { renderTextWithEntityLinks } from '@/components/CustomAi/DavisMarkdown';

export interface ISimplificationSummary {
  confidence?: string;
  alertDigest?: string;
  directCause?: string;
  keyEvidence?: string[];
  recommendations?: string[];
}

interface IProps {
  simplification?: ISimplificationSummary | null;
}

const EVIDENCE_COLLAPSE_LIMIT = 5;

function cleanLines(items?: string[]): string[] {
  if (!Array.isArray(items)) {
    return [];
  }
  return items.map((v) => (v || '').trim()).filter(Boolean);
}

function resolveConfidenceBadge(
  raw?: string,
): { label: string; variant: 'success' | 'warning' | 'secondary' | 'outline' } | null {
  const clean = (raw || '').trim();
  if (!clean) return null;
  const upper = clean.toUpperCase();
  if (upper === 'HIGH' || clean === '高') return { label: '置信度：高', variant: 'success' };
  if (upper === 'MEDIUM' || upper === 'MID' || clean === '中') return { label: '置信度：中', variant: 'warning' };
  if (upper === 'LOW' || clean === '低') return { label: '置信度：低', variant: 'secondary' };
  return { label: `置信度：${clean}`, variant: 'outline' };
}

function EvidenceSection({
  evidenceList,
  onNavigate,
}: {
  evidenceList: string[];
  onNavigate: (url: string) => void;
}) {
  const [expanded, setExpanded] = React.useState(false);
  if (evidenceList.length === 0) return null;

  const overflowCount = evidenceList.length - EVIDENCE_COLLAPSE_LIMIT;
  const visible = expanded || overflowCount <= 0 ? evidenceList : evidenceList.slice(0, EVIDENCE_COLLAPSE_LIMIT);

  return (
    <div className="flex flex-col gap-2">
      <div className="flex items-center justify-between">
        <span className="flex items-center gap-1.5 text-xs font-semibold text-muted-foreground">
          <FlaskConical className="size-3.5 text-primary" />
          关键观测证据链
        </span>
        <Badge variant="secondary">{evidenceList.length} 项证据</Badge>
      </div>
      <ol className="m-0 flex list-none flex-col gap-1.5 pl-0">
        {visible.map((item, idx) => (
          <li
            key={idx}
            className="flex items-start gap-2 rounded-md border border-border/70 bg-muted/40 px-3 py-2 text-xs leading-relaxed text-foreground"
          >
            <span className="mt-0.5 flex size-4 shrink-0 items-center justify-center rounded bg-secondary font-mono text-xs font-semibold text-secondary-foreground">
              {idx + 1}
            </span>
            <span className="min-w-0 flex-1">{renderTextWithEntityLinks(item, onNavigate)}</span>
          </li>
        ))}
      </ol>
      {overflowCount > 0 && (
        <div>
          <Button variant="ghost" size="sm" onClick={() => setExpanded((v) => !v)}>
            {expanded ? <ChevronUp data-icon="inline-start" /> : <ChevronDown data-icon="inline-start" />}
            {expanded ? '收起证据' : `展开其余 ${overflowCount} 条证据`}
          </Button>
        </div>
      )}
    </div>
  );
}

function RecommendationSection({
  recommendList,
  onNavigate,
}: {
  recommendList: string[];
  onNavigate: (url: string) => void;
}) {
  if (recommendList.length === 0) return null;
  return (
    <>
      <Separator />
      <div className="flex flex-col gap-2">
        <div className="flex items-center justify-between">
          <span className="flex items-center gap-1.5 text-xs font-semibold text-muted-foreground">
            <CheckCircle2 className="size-3.5 text-success" />
            止损与修复建议
          </span>
          <Badge variant="outline">{recommendList.length} 条建议</Badge>
        </div>
        <ul className="m-0 flex list-none flex-col gap-1.5 pl-0">
          {recommendList.map((item, idx) => (
            <li key={idx} className="flex items-start gap-2 text-sm leading-relaxed text-foreground">
              <CheckCircle2 className="mt-1 size-4 shrink-0 text-success" />
              <span>{renderTextWithEntityLinks(item, onNavigate)}</span>
            </li>
          ))}
        </ul>
      </div>
    </>
  );
}

const AiSummaryPanel: React.FC<IProps> = ({ simplification }) => {
  const history = useHistory();
  if (!simplification) return null;

  const confBadge = resolveConfidenceBadge(simplification.confidence);
  const digest = (simplification.alertDigest || '').trim();
  const cause = (simplification.directCause || '').trim();
  const evidenceList = cleanLines(simplification.keyEvidence);
  const recommendList = cleanLines(simplification.recommendations);

  if (!confBadge && !digest && !cause && evidenceList.length === 0 && recommendList.length === 0) {
    return null;
  }
  const onNavigate = (url: string) => history.push(url);

  return (
    <div className="davis-ui my-2">
      <Card>
        <CardHeader className="pb-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <span className="flex size-7 items-center justify-center rounded-md bg-primary/10 text-primary">
                <Sparkles className="size-4" />
              </span>
              <div className="flex flex-col gap-0.5">
                <CardTitle>Davis AI 故障根因诊断报告</CardTitle>
                <CardDescription>基于 Google ADK + 可观测 MCP 多维遥测证据自动收敛</CardDescription>
              </div>
            </div>
            {confBadge && <Badge variant={confBadge.variant}>{confBadge.label}</Badge>}
          </div>
        </CardHeader>

        <CardContent className="flex flex-col gap-4">
          {digest && (
            <div className="flex flex-col gap-1">
              <span className="flex items-center gap-1.5 text-xs font-semibold text-muted-foreground">
                <FileText className="size-3.5 text-primary" />
                故障摘要
              </span>
              <p className="m-0 text-sm leading-relaxed text-foreground">{renderTextWithEntityLinks(digest, onNavigate)}</p>
            </div>
          )}

          {cause && (
            <Alert variant="primary">
              <AlertTitle className="text-primary">
                <Crosshair className="size-4" />
                直接根因结论
              </AlertTitle>
              <AlertDescription className="pt-1 font-medium text-foreground">
                {renderTextWithEntityLinks(cause, onNavigate)}
              </AlertDescription>
            </Alert>
          )}

          <EvidenceSection evidenceList={evidenceList} onNavigate={onNavigate} />
          <RecommendationSection recommendList={recommendList} onNavigate={onNavigate} />
        </CardContent>
      </Card>
    </div>
  );
};

export default AiSummaryPanel;
