import * as React from 'react';
import { cn } from '@/lib/utils';

export function InputGroup({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return (
    <div
      data-slot="input-group"
      className={cn(
        'flex flex-col gap-1.5 rounded-lg border border-input bg-background p-2.5 shadow-sm transition-colors focus-within:border-primary focus-within:ring-1 focus-within:ring-ring',
        className,
      )}
      {...props}
    />
  );
}

export const InputGroupInput = React.forwardRef<HTMLInputElement, React.InputHTMLAttributes<HTMLInputElement>>(
  ({ className, ...props }, ref) => (
    <input
      ref={ref}
      data-slot="input-group-input"
      className={cn(
        'w-full bg-transparent px-1 py-1 text-sm text-foreground placeholder:text-muted-foreground focus:outline-none disabled:opacity-50',
        className,
      )}
      {...props}
    />
  ),
);
InputGroupInput.displayName = 'InputGroupInput';

export const InputGroupTextarea = React.forwardRef<
  HTMLTextAreaElement,
  React.TextareaHTMLAttributes<HTMLTextAreaElement>
>(({ className, ...props }, ref) => (
  <textarea
    ref={ref}
    data-slot="input-group-textarea"
    className={cn(
      'min-h-[56px] max-h-40 w-full resize-none bg-transparent px-1 py-0.5 text-sm leading-relaxed text-foreground placeholder:text-muted-foreground focus:outline-none disabled:opacity-50',
      className,
    )}
    {...props}
  />
));
InputGroupTextarea.displayName = 'InputGroupTextarea';

export function InputGroupAddon({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return (
    <div
      data-slot="input-group-addon"
      className={cn('flex items-center justify-between gap-2', className)}
      {...props}
    />
  );
}
