import * as React from 'react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import remarkBreaks from 'remark-breaks';
import { ExternalLink, GitBranch, AlertTriangle } from 'lucide-react';
import {
  CodeBlock,
  CodeBlockActions,
  CodeBlockContent,
  CodeBlockCopyButton,
  CodeBlockHeader,
  CodeBlockTitle,
} from '@/components/ui/code-block';

const TRACE_ID_EXACT_RE = /^[0-9a-f]{32}$/i;
const INCIDENT_ID_EXACT_RE = /^INC-[A-Za-z0-9_-]{3,}$/i;
const ENTITY_SPLIT_RE = /\b([0-9a-f]{32}|INC-[A-Za-z0-9_-]{3,})\b/gi;

export interface DavisMarkdownProps {
  content: string;
  onNavigateEntity?: (targetUrl: string) => void;
}

export function EntityDeepLinkChip({
  token,
  onNavigate,
}: {
  token: string;
  onNavigate?: (targetUrl: string) => void;
}) {
  const clean = token.trim();
  if (TRACE_ID_EXACT_RE.test(clean)) {
    const url = `/trace/detail?id=${encodeURIComponent(clean)}`;
    return (
      <button
        type="button"
        onClick={() => (onNavigate ? onNavigate(url) : window.open(url, '_blank'))}
        title={`跳转查看调用链 ${clean}`}
        className="mx-0.5 inline-flex items-center gap-1 rounded border border-primary/30 bg-primary/10 px-1.5 py-0.5 font-mono text-xs font-medium text-primary transition-colors hover:bg-primary/20"
      >
        <GitBranch className="size-3 shrink-0" />
        <span>
          {clean.slice(0, 8)}…{clean.slice(-4)}
        </span>
        <ExternalLink className="size-3 shrink-0" />
      </button>
    );
  }

  if (INCIDENT_ID_EXACT_RE.test(clean)) {
    const url = `/incident?incidentId=${encodeURIComponent(clean)}`;
    return (
      <button
        type="button"
        onClick={() => (onNavigate ? onNavigate(url) : window.open(url, '_blank'))}
        title={`跳转查看故障单 ${clean}`}
        className="mx-0.5 inline-flex items-center gap-1 rounded border border-border bg-secondary px-1.5 py-0.5 font-mono text-xs font-medium text-secondary-foreground transition-colors hover:bg-accent"
      >
        <AlertTriangle className="size-3 shrink-0 text-alert" />
        <span>{clean}</span>
        <ExternalLink className="size-3 shrink-0" />
      </button>
    );
  }

  return null;
}

export function renderTextWithEntityLinks(
  text: string,
  onNavigate?: (targetUrl: string) => void,
): React.ReactNode {
  if (!text) {
    return text;
  }
  const segments = text.split(ENTITY_SPLIT_RE);
  if (segments.length === 1) {
    return text;
  }
  return segments.map((part, idx) => {
    if (TRACE_ID_EXACT_RE.test(part) || INCIDENT_ID_EXACT_RE.test(part)) {
      return <EntityDeepLinkChip key={`${part}-${idx}`} token={part} onNavigate={onNavigate} />;
    }
    return <React.Fragment key={idx}>{part}</React.Fragment>;
  });
}

function MarkdownCode({
  inline,
  className,
  children,
  onNavigate,
}: {
  inline?: boolean;
  className?: string;
  children: React.ReactNode;
  onNavigate?: (targetUrl: string) => void;
}) {
  const raw = String(children ?? '').replace(/\n$/, '');
  if (inline) {
    if (TRACE_ID_EXACT_RE.test(raw) || INCIDENT_ID_EXACT_RE.test(raw)) {
      return <EntityDeepLinkChip token={raw} onNavigate={onNavigate} />;
    }
    return (
      <code className="rounded border border-border/80 bg-muted px-1.5 py-0.5 font-mono text-xs text-foreground">
        {raw}
      </code>
    );
  }
  const langMatch = /language-(\w+)/.exec(className || '');
  const lang = langMatch ? langMatch[1] : 'code';
  return (
    <CodeBlock className="my-1">
      <CodeBlockHeader>
        <CodeBlockTitle>{lang}</CodeBlockTitle>
        <CodeBlockActions>
          <CodeBlockCopyButton value={raw} />
        </CodeBlockActions>
      </CodeBlockHeader>
      <CodeBlockContent wrap className="max-h-80">
        {raw}
      </CodeBlockContent>
    </CodeBlock>
  );
}

function buildMarkdownComponents(onNavigateEntity?: (targetUrl: string) => void) {
  return {
    h1: ({ children }: { children: React.ReactNode }) => <h3 className="m-0 mt-1 text-lg font-semibold text-foreground">{children}</h3>,
    h2: ({ children }: { children: React.ReactNode }) => <h4 className="m-0 mt-1 text-md font-semibold text-foreground">{children}</h4>,
    h3: ({ children }: { children: React.ReactNode }) => <h5 className="m-0 mt-0.5 text-sm font-semibold text-foreground">{children}</h5>,
    p: ({ children }: { children: React.ReactNode }) => <p className="m-0 leading-relaxed">{enhanceChildren(children, onNavigateEntity)}</p>,
    ul: ({ children }: { children: React.ReactNode }) => <ul className="m-0 flex flex-col gap-1 pl-5 list-disc">{children}</ul>,
    ol: ({ children }: { children: React.ReactNode }) => <ol className="m-0 flex flex-col gap-1 pl-5 list-decimal">{children}</ol>,
    li: ({ children }: { children: React.ReactNode }) => <li className="leading-relaxed">{enhanceChildren(children, onNavigateEntity)}</li>,
    blockquote: ({ children }: { children: React.ReactNode }) => (
      <blockquote className="m-0 rounded-r-md border-l-2 border-primary bg-muted/60 px-3 py-1.5 text-xs text-muted-foreground">
        {children}
      </blockquote>
    ),
    table: ({ children }: { children: React.ReactNode }) => (
      <div className="my-1 w-full overflow-x-auto rounded-md border border-border">
        <table className="w-full border-collapse text-left text-xs">{children}</table>
      </div>
    ),
    thead: ({ children }: { children: React.ReactNode }) => <thead className="bg-muted/80 text-muted-foreground">{children}</thead>,
    th: ({ children }: { children: React.ReactNode }) => <th className="border-b border-border px-2.5 py-1.5 font-semibold">{children}</th>,
    td: ({ children }: { children: React.ReactNode }) => (
      <td className="border-b border-border/60 px-2.5 py-1.5 align-top">{enhanceChildren(children, onNavigateEntity)}</td>
    ),
    code: ({ inline, className, children }: { inline?: boolean; className?: string; children: React.ReactNode }) => (
      <MarkdownCode inline={inline} className={className} onNavigate={onNavigateEntity}>
        {children}
      </MarkdownCode>
    ),
  };
}

export function DavisMarkdown({ content, onNavigateEntity }: DavisMarkdownProps) {
  const components = React.useMemo(() => buildMarkdownComponents(onNavigateEntity), [onNavigateEntity]);
  return (
    <div className="davis-markdown flex flex-col gap-2.5 text-sm leading-relaxed text-foreground">
      <ReactMarkdown remarkPlugins={[remarkGfm, remarkBreaks]} components={components}>
        {content}
      </ReactMarkdown>
    </div>
  );
}

function enhanceChildren(
  children: React.ReactNode,
  onNavigate?: (targetUrl: string) => void,
): React.ReactNode {
  return React.Children.map(children, (child) => {
    if (typeof child === 'string') {
      return renderTextWithEntityLinks(child, onNavigate);
    }
    return child;
  });
}
