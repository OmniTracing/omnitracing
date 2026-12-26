import * as React from 'react';
import { cn } from '@/lib/utils';

export function AttachmentGroup({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return <div data-slot="attachment-group" className={cn('flex flex-wrap items-center gap-1.5', className)} {...props} />;
}

export function Attachment({
  state = 'done',
  className,
  ...props
}: React.HTMLAttributes<HTMLDivElement> & { state?: 'idle' | 'uploading' | 'processing' | 'error' | 'done' }) {
  return (
    <div
      data-slot="attachment"
      data-state={state}
      className={cn(
        'inline-flex items-center gap-1.5 rounded-md border border-border bg-muted/70 px-2 py-1 text-xs text-foreground',
        state === 'error' && 'border-destructive/40 text-destructive',
        className,
      )}
      {...props}
    />
  );
}

export function AttachmentMedia({ className, ...props }: React.HTMLAttributes<HTMLSpanElement>) {
  return <span className={cn('inline-flex items-center text-primary [&_svg]:size-3.5', className)} {...props} />;
}

export function AttachmentContent({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return <div className={cn('flex items-center gap-1 min-w-0', className)} {...props} />;
}

export function AttachmentTitle({ className, ...props }: React.HTMLAttributes<HTMLSpanElement>) {
  return <span className={cn('font-medium truncate max-w-[180px]', className)} {...props} />;
}

export function AttachmentDescription({ className, ...props }: React.HTMLAttributes<HTMLSpanElement>) {
  return <span className={cn('text-muted-foreground', className)} {...props} />;
}

export function AttachmentActions({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return <div className={cn('inline-flex items-center', className)} {...props} />;
}

export function AttachmentAction({ className, ...props }: React.ButtonHTMLAttributes<HTMLButtonElement>) {
  return (
    <button
      type="button"
      className={cn('inline-flex size-4 items-center justify-center rounded text-muted-foreground hover:bg-accent hover:text-foreground [&_svg]:size-3', className)}
      {...props}
    />
  );
}

export function Marker({
  variant = 'separator',
  className,
  children,
  ...props
}: React.HTMLAttributes<HTMLDivElement> & { variant?: 'default' | 'separator' | 'border' }) {
  if (variant === 'separator') {
    return (
      <div data-slot="marker" className={cn('flex items-center gap-3 py-1', className)} {...props}>
        <div className="h-px flex-1 bg-border" />
        <div className="flex items-center gap-1.5 text-xs text-muted-foreground">{children}</div>
        <div className="h-px flex-1 bg-border" />
      </div>
    );
  }
  return (
    <div
      data-slot="marker"
      className={cn(
        'flex items-center gap-1.5 py-1 text-xs text-muted-foreground',
        variant === 'border' && 'border-b border-border pb-2',
        className,
      )}
      {...props}
    >
      {children}
    </div>
  );
}

export function MarkerIcon({ className, ...props }: React.HTMLAttributes<HTMLSpanElement>) {
  return <span className={cn('inline-flex items-center [&_svg]:size-3.5', className)} {...props} />;
}

export function MarkerContent({ className, ...props }: React.HTMLAttributes<HTMLSpanElement>) {
  return <span className={cn('font-medium', className)} {...props} />;
}
