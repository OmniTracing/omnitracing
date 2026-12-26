import * as React from 'react';
import { Check, Copy } from 'lucide-react';
import { cn } from '@/lib/utils';
import { Button } from '@/components/ui/button';

export function CodeBlock({
  size = 'default',
  variant = 'default',
  className,
  ...props
}: React.HTMLAttributes<HTMLDivElement> & {
  size?: 'default' | 'sm';
  variant?: 'default' | 'destructive';
}) {
  return (
    <div
      data-slot="code-block"
      data-size={size}
      className={cn(
        'group relative overflow-hidden rounded-md border border-border bg-card',
        variant === 'destructive' && 'border-destructive/40 bg-destructive/5 text-destructive',
        className,
      )}
      {...props}
    />
  );
}

export function CodeBlockHeader({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return (
    <div
      data-slot="code-block-header"
      className={cn('flex items-center justify-between border-b border-border bg-muted/60 px-2.5 py-1 text-xs text-muted-foreground', className)}
      {...props}
    />
  );
}

export function CodeBlockTitle({ className, ...props }: React.HTMLAttributes<HTMLSpanElement>) {
  return <span className={cn('font-mono text-xs font-medium', className)} {...props} />;
}

export function CodeBlockActions({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return <div className={cn('flex items-center gap-1', className)} {...props} />;
}

export function CodeBlockCopyButton({ value }: { value: string }) {
  const [copied, setCopied] = React.useState(false);

  const handleCopy = async () => {
    if (!value) {
      return;
    }
    try {
      await navigator.clipboard.writeText(value);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1600);
    } catch (err) {
      console.warn('[CodeBlock] clipboard copy failed', err);
    }
  };

  return (
    <Button variant="ghost" size="icon-sm" onClick={handleCopy} aria-label="复制内容">
      {copied ? <Check className="text-success" /> : <Copy />}
    </Button>
  );
}

export function CodeBlockContent({
  wrap = false,
  className,
  children,
  ...props
}: React.HTMLAttributes<HTMLPreElement> & { wrap?: boolean }) {
  return (
    <pre
      data-slot="code-block-content"
      className={cn(
        'm-0 overflow-auto p-2.5 font-mono text-xs leading-relaxed text-foreground',
        wrap ? 'whitespace-pre-wrap break-words' : 'whitespace-pre',
        className,
      )}
      {...props}
    >
      {children}
    </pre>
  );
}
