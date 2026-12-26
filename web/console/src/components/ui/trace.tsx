import * as React from 'react';
import { ChevronRight } from 'lucide-react';
import { cn } from '@/lib/utils';

export type TraceStatus = 'running' | 'error' | 'pending';

export function Trace({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return (
    <div
      data-slot="trace"
      className={cn('flex w-full flex-col gap-1 rounded-lg border border-border/80 bg-muted/40 p-2', className)}
      {...props}
    />
  );
}

export function TraceLine({
  status,
  className,
  children,
  ...props
}: React.HTMLAttributes<HTMLDivElement> & { status?: TraceStatus }) {
  return (
    <div
      data-slot="trace-line"
      data-status={status}
      className={cn(
        'flex w-full items-center gap-2 rounded-md px-2 py-1 text-xs',
        status === 'error' ? 'text-destructive' : 'text-foreground',
        className,
      )}
      {...props}
    >
      {children}
    </div>
  );
}

export function TraceIcon({ className, ...props }: React.HTMLAttributes<HTMLSpanElement>) {
  return (
    <span
      data-slot="trace-icon"
      className={cn('inline-flex shrink-0 items-center justify-center text-muted-foreground', className)}
      {...props}
    />
  );
}

export function TraceTitle({
  className,
  shimmer = false,
  ...props
}: React.HTMLAttributes<HTMLSpanElement> & { shimmer?: boolean }) {
  return (
    <span
      data-slot="trace-title"
      className={cn('min-w-0 flex-1 truncate font-medium', shimmer && 'shimmer', className)}
      {...props}
    />
  );
}

export function TraceDescription({ className, ...props }: React.HTMLAttributes<HTMLSpanElement>) {
  return (
    <span
      data-slot="trace-description"
      className={cn('shrink-0 font-mono text-xs text-muted-foreground', className)}
      {...props}
    />
  );
}

interface TraceCollapsibleContextValue {
  open: boolean;
  toggle: () => void;
}

const TraceCollapsibleContext = React.createContext<TraceCollapsibleContextValue>({
  open: false,
  toggle: () => undefined,
});

export function TraceCollapsible({
  defaultOpen = false,
  open: controlledOpen,
  onOpenChange,
  className,
  children,
}: {
  defaultOpen?: boolean;
  open?: boolean;
  onOpenChange?: (open: boolean) => void;
  className?: string;
  children: React.ReactNode;
}) {
  const [uncontrolledOpen, setUncontrolledOpen] = React.useState(defaultOpen);
  const isOpen = controlledOpen !== undefined ? controlledOpen : uncontrolledOpen;

  const toggle = React.useCallback(() => {
    const next = !isOpen;
    if (controlledOpen === undefined) {
      setUncontrolledOpen(next);
    }
    if (onOpenChange) {
      onOpenChange(next);
    }
  }, [isOpen, controlledOpen, onOpenChange]);

  return (
    <TraceCollapsibleContext.Provider value={{ open: isOpen, toggle }}>
      <div data-slot="trace-collapsible" data-state={isOpen ? 'open' : 'closed'} className={cn('flex flex-col', className)}>
        {children}
      </div>
    </TraceCollapsibleContext.Provider>
  );
}

export function TraceCollapsibleTrigger({ className, children }: { className?: string; children: React.ReactNode }) {
  const { open, toggle } = React.useContext(TraceCollapsibleContext);
  return (
    <button
      type="button"
      aria-expanded={open}
      onClick={toggle}
      data-slot="trace-collapsible-trigger"
      className={cn('flex w-full items-center gap-1 rounded-md text-left transition-colors hover:bg-accent/70', className)}
    >
      <ChevronRight
        className={cn('ml-1 size-3.5 shrink-0 text-muted-foreground transition-transform duration-150', open && 'rotate-90')}
      />
      <div className="min-w-0 flex-1">{children}</div>
    </button>
  );
}

export function TraceCollapsibleContent({ className, children }: React.HTMLAttributes<HTMLDivElement>) {
  const { open } = React.useContext(TraceCollapsibleContext);
  if (!open) {
    return null;
  }
  return (
    <div data-slot="trace-collapsible-content" className={cn('pl-6 pr-2 pb-1.5 pt-1 flex flex-col gap-1.5', className)}>
      {children}
    </div>
  );
}
