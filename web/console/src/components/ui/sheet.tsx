import * as React from 'react';
import * as ReactDOM from 'react-dom';
import { cn } from '@/lib/utils';

interface SheetContextValue {
  open: boolean;
  onOpenChange: (open: boolean) => void;
}

const SheetContext = React.createContext<SheetContextValue>({
  open: false,
  onOpenChange: () => undefined,
});

export interface SheetProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  children: React.ReactNode;
}

export function Sheet({ open, onOpenChange, children }: SheetProps) {
  React.useEffect(() => {
    if (!open) {
      return undefined;
    }
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        onOpenChange(false);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, onOpenChange]);

  return <SheetContext.Provider value={{ open, onOpenChange }}>{children}</SheetContext.Provider>;
}

const SHEET_TRANSITION_MS = 220;

function useDrawerTransition(open: boolean) {
  const [mounted, setMounted] = React.useState(open);
  const [entered, setEntered] = React.useState(false);

  React.useEffect(() => {
    if (open) {
      setMounted(true);
      let raf2 = 0;
      const raf1 = window.requestAnimationFrame(() => {
        raf2 = window.requestAnimationFrame(() => setEntered(true));
      });
      return () => {
        window.cancelAnimationFrame(raf1);
        if (raf2) window.cancelAnimationFrame(raf2);
      };
    }
    setEntered(false);
    const timer = window.setTimeout(() => setMounted(false), SHEET_TRANSITION_MS);
    return () => window.clearTimeout(timer);
  }, [open]);

  return { mounted, entered };
}

export interface SheetContentProps extends React.HTMLAttributes<HTMLDivElement> {
  showBackdrop?: boolean;
}

export function SheetContent({ className, style, showBackdrop = true, children, ...props }: SheetContentProps) {
  const { open, onOpenChange } = React.useContext(SheetContext);
  const { mounted, entered } = useDrawerTransition(open);

  if (!mounted || typeof document === 'undefined') {
    return null;
  }

  return ReactDOM.createPortal(
    <div className="davis-ui fixed inset-0 pointer-events-none" style={{ zIndex: 1050 }}>
      {showBackdrop && (
        <div
          aria-hidden="true"
          onClick={() => onOpenChange(false)}
          style={{
            opacity: entered ? 1 : 0,
            transition: `opacity ${SHEET_TRANSITION_MS}ms ease`,
          }}
          className="fixed inset-0 bg-foreground/25 backdrop-blur-[1px] pointer-events-auto"
        />
      )}
      <section
        role="dialog"
        aria-modal={showBackdrop}
        style={{
          ...style,
          transform: entered ? 'translateX(0)' : 'translateX(100%)',
          transition: `transform ${SHEET_TRANSITION_MS}ms cubic-bezier(0.16, 1, 0.3, 1), width ${SHEET_TRANSITION_MS}ms cubic-bezier(0.16, 1, 0.3, 1)`,
          boxShadow: '-12px 0 36px rgba(15, 23, 42, 0.16)',
        }}
        className={cn(
          'pointer-events-auto fixed inset-y-0 right-0 flex h-full flex-col border-l border-border bg-background text-foreground',
          className,
        )}
        {...props}
      >
        {children}
      </section>
    </div>,
    document.body,
  );
}

export function SheetHeader({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return <div className={cn('flex items-center justify-between gap-2 border-b border-border px-4 py-3', className)} {...props} />;
}

export function SheetTitle({ className, ...props }: React.HTMLAttributes<HTMLHeadingElement>) {
  return <h2 className={cn('text-md font-semibold leading-none tracking-tight text-foreground m-0', className)} {...props} />;
}

export function SheetDescription({ className, ...props }: React.HTMLAttributes<HTMLParagraphElement>) {
  return <p className={cn('text-xs text-muted-foreground m-0', className)} {...props} />;
}
