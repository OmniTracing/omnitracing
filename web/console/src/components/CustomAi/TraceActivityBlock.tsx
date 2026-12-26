import * as React from 'react';
import { AlertCircle, BookOpen, CheckCircle2, Loader2, Wrench } from 'lucide-react';
import {
  Trace,
  TraceCollapsible,
  TraceCollapsibleContent,
  TraceCollapsibleTrigger,
  TraceDescription,
  TraceIcon,
  TraceLine,
  TraceTitle,
  type TraceStatus,
} from '@/components/ui/trace';
import {
  CodeBlock,
  CodeBlockActions,
  CodeBlockContent,
  CodeBlockCopyButton,
  CodeBlockHeader,
  CodeBlockTitle,
} from '@/components/ui/code-block';
import { describeToolCall } from './pageContext';
import type { ReasoningActivity, ToolCallActivity } from './types';

function mapTraceStatus(status: ToolCallActivity['status']): TraceStatus | undefined {
  if (status === 'running') {
    return 'running';
  }
  if (status === 'error') {
    return 'error';
  }
  return undefined;
}

function formatDuration(item: ToolCallActivity): string {
  if (item.status === 'running' || item.durationMs <= 0) {
    return '';
  }
  if (item.durationMs < 1000) {
    return `${item.durationMs}ms`;
  }
  return `${(item.durationMs / 1000).toFixed(1)}s`;
}

function ToolRowIcon({ toolName, status }: { toolName: string; status: ToolCallActivity['status'] }) {
  if (status === 'running') {
    return <Loader2 className="animate-spin text-primary" />;
  }
  if (status === 'error') {
    return <AlertCircle className="text-destructive" />;
  }
  if (toolName.startsWith('load_skill')) {
    return <BookOpen className="text-primary" />;
  }
  return <CheckCircle2 className="text-success" />;
}

function SingleToolRow({ item }: { item: ToolCallActivity }) {
  const { summary } = describeToolCall(item.toolName, item.argsText);
  const traceStatus = mapTraceStatus(item.status);
  const durationLabel = formatDuration(item);
  const outputText = item.status === 'running' ? '' : item.outputText;
  const hasArgs = Boolean(item.argsText && item.argsText !== '{}');

  const line = (
    <TraceLine status={traceStatus}>
      <TraceIcon>
        <ToolRowIcon toolName={item.toolName} status={item.status} />
      </TraceIcon>
      <TraceTitle shimmer={item.status === 'running'}>{summary}</TraceTitle>
      {durationLabel && <TraceDescription>{durationLabel}</TraceDescription>}
    </TraceLine>
  );

  if (!hasArgs && !outputText) {
    return line;
  }

  return (
    <TraceCollapsible defaultOpen={false}>
      <TraceCollapsibleTrigger>{line}</TraceCollapsibleTrigger>
      <TraceCollapsibleContent>
        {hasArgs && (
          <CodeBlock size="sm">
            <CodeBlockHeader>
              <CodeBlockTitle>{item.toolName} · 入参</CodeBlockTitle>
              <CodeBlockActions>
                <CodeBlockCopyButton value={item.argsText} />
              </CodeBlockActions>
            </CodeBlockHeader>
            <CodeBlockContent wrap className="max-h-36">
              {item.argsText}
            </CodeBlockContent>
          </CodeBlock>
        )}
        {outputText && (
          <CodeBlock size="sm" variant={item.status === 'error' ? 'destructive' : 'default'}>
            <CodeBlockHeader>
              <CodeBlockTitle>观测返回摘要</CodeBlockTitle>
              <CodeBlockActions>
                <CodeBlockCopyButton value={outputText} />
              </CodeBlockActions>
            </CodeBlockHeader>
            <CodeBlockContent wrap className="max-h-64">
              {outputText}
            </CodeBlockContent>
          </CodeBlock>
        )}
      </TraceCollapsibleContent>
    </TraceCollapsible>
  );
}

function resolveTraceBanner(
  tools: ToolCallActivity[],
  reasoning: ReasoningActivity | null,
): { status: TraceStatus | undefined; title: string } {
  const runningCount = tools.filter((t) => t.status === 'running').length;
  const errorCount = tools.filter((t) => t.status === 'error').length;
  const isRunning = runningCount > 0 || Boolean(reasoning?.isStreaming);
  const status: TraceStatus | undefined = isRunning ? 'running' : errorCount > 0 ? 'error' : undefined;

  if (runningCount > 0) {
    return { status, title: `正在执行可观测取证（已完成 ${tools.length - runningCount}/${tools.length} 步）` };
  }
  if (tools.length > 0) {
    return { status, title: `已完成 ${tools.length} 步可观测排障取证` };
  }
  return { status, title: reasoning?.isStreaming ? '正在分析排障路径…' : '排障推理记录' };
}

export function TraceActivityBlock({
  tools,
  reasoning,
}: {
  tools: ToolCallActivity[];
  reasoning: ReasoningActivity | null;
}) {
  if (tools.length === 0 && !reasoning) {
    return null;
  }
  const { status, title } = resolveTraceBanner(tools, reasoning);

  return (
    <Trace className="w-full">
      <TraceCollapsible defaultOpen={status === 'running' || tools.length <= 4}>
        <TraceCollapsibleTrigger>
          <TraceLine status={status}>
            <TraceIcon>
              {status === 'running' ? <Loader2 className="animate-spin text-primary" /> : <Wrench className="text-primary" />}
            </TraceIcon>
            <TraceTitle shimmer={status === 'running'}>{title}</TraceTitle>
            {tools.length > 0 && <TraceDescription>{tools.length} steps</TraceDescription>}
          </TraceLine>
        </TraceCollapsibleTrigger>
        <TraceCollapsibleContent className="pl-2 pr-0">
          {reasoning && reasoning.text.trim() && (
            <div className="rounded-md bg-background/70 px-2.5 py-2 text-xs leading-relaxed text-muted-foreground whitespace-pre-wrap">
              {reasoning.text}
            </div>
          )}
          <div className="flex flex-col gap-0.5">
            {tools.map((tool) => (
              <SingleToolRow key={tool.id} item={tool} />
            ))}
          </div>
        </TraceCollapsibleContent>
      </TraceCollapsible>
    </Trace>
  );
}
