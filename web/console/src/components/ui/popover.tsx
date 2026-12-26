import * as React from 'react';
import { cn } from '@/lib/utils';

interface PopoverContextValue {
  open: boolean;
  setOpen: (next: boolean) => void;
}

const PopoverContext = React.createContext<PopoverContextValue>({
  open: false,
  setOpen: () => undefined,
});

export interface PopoverProps {
  open?: boolean;
  onOpenChange?: (open: boolean) => void;
  children: React.ReactNode;
}

export function Popover({ open: controlledOpen, onOpenChange, children }: PopoverProps) {
  const [uncontrolledOpen, setUncontrolledOpen] = React.useState(false);
  const rootRef = React.useRef<HTMLDivElement | null>(null);
  const isOpen = controlledOpen !== undefined ? controlledOpen : uncontrolledOpen;

  const setOpen = React.useCallback(
    (next: boolean) => {
      if (controlledOpen === undefined) {
        setUncontrolledOpen(next);
      }
      if (onOpenChange) {
        onOpenChange(next);
      }
    },
    [controlledOpen, onOpenChange],
  );

  React.useEffect(() => {
    if (!isOpen) {
      return undefined;
    }
    const handleOutside = (e: MouseEvent) => {
      const node = rootRef.current;
      if (node && e.target instanceof Node && !node.contains(e.target)) {
        setOpen(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    return () => document.removeEventListener('mousedown', handleOutside);
  }, [isOpen, setOpen]);

  return (
    <PopoverContext.Provider value={{ open: isOpen, setOpen }}>
      <div ref={rootRef} className="relative inline-flex">
        {children}
      </div>
    </PopoverContext.Provider>
  );
}

export function PopoverTrigger({ children }: { children: React.ReactNode }) {
  const { open, setOpen } = React.useContext(PopoverContext);
  return (
    <span onClick={() => setOpen(!open)} className="inline-flex">
      {children}
    </span>
  );
}

export function PopoverContent({
  className,
  align = 'end',
  side = 'top',
  ...props
}: React.HTMLAttributes<HTMLDivElement> & { align?: 'start' | 'end'; side?: 'top' | 'bottom' }) {
  const { open } = React.useContext(PopoverContext);
  if (!open) {
    return null;
  }
  return (
    <div
      data-slot="popover-content"
      className={cn(
        'absolute w-72 rounded-lg border border-border bg-popover p-3 text-popover-foreground shadow-mf',
        side === 'top' ? 'bottom-full mb-2' : 'top-full mt-2',
        align === 'end' ? 'right-0' : 'left-0',
        className,
      )}
      style={{ zIndex: 40 }}
      {...props}
    />
  );
}
