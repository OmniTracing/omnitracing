import * as React from 'react';
import { cva, type VariantProps } from 'class-variance-authority';
import { cn } from '@/lib/utils';

export function Message({
  align = 'start',
  className,
  ...props
}: React.HTMLAttributes<HTMLDivElement> & { align?: 'start' | 'end' }) {
  return (
    <div
      data-slot="message"
      data-align={align}
      className={cn(
        'flex w-full gap-2.5',
        align === 'end' ? 'flex-row-reverse justify-start' : 'flex-row justify-start',
        className,
      )}
      {...props}
    />
  );
}

export function MessageAvatar({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return <div data-slot="message-avatar" className={cn('mt-0.5 shrink-0', className)} {...props} />;
}

export function MessageContent({
  align = 'start',
  className,
  ...props
}: React.HTMLAttributes<HTMLDivElement> & { align?: 'start' | 'end' }) {
  return (
    <div
      data-slot="message-content"
      className={cn(
        'flex min-w-0 max-w-[92%] flex-col gap-2',
        align === 'end' ? 'items-end' : 'items-start flex-1',
        className,
      )}
      {...props}
    />
  );
}

export function MessageHeader({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return <div data-slot="message-header" className={cn('flex items-center gap-2 text-xs font-medium text-muted-foreground', className)} {...props} />;
}

export function MessageFooter({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return <div data-slot="message-footer" className={cn('flex items-center gap-1.5 text-xs text-muted-foreground', className)} {...props} />;
}

const bubbleVariants = cva('relative max-w-full rounded-xl px-3.5 py-2.5 text-sm leading-relaxed', {
  variants: {
    variant: {
      default: 'bg-primary text-primary-foreground shadow-sm',
      secondary: 'bg-secondary text-secondary-foreground',
      muted: 'bg-muted text-foreground border border-border/70',
      outline: 'border border-border bg-card text-card-foreground shadow-sm',
      ghost: 'bg-transparent px-0 py-0 text-foreground',
      destructive: 'border border-destructive/30 bg-destructive/10 text-destructive',
    },
    align: {
      start: 'rounded-tl-sm',
      end: 'rounded-tr-sm',
    },
  },
  defaultVariants: {
    variant: 'outline',
    align: 'start',
  },
});

export interface BubbleProps extends React.HTMLAttributes<HTMLDivElement>, VariantProps<typeof bubbleVariants> {}

export function Bubble({ className, variant, align, ...props }: BubbleProps) {
  return <div data-slot="bubble" className={cn(bubbleVariants({ variant, align }), className)} {...props} />;
}

export function BubbleContent({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return <div data-slot="bubble-content" className={cn('min-w-0 break-words', className)} {...props} />;
}
