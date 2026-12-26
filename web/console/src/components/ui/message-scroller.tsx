import * as React from 'react';
import { ArrowDown } from 'lucide-react';
import { cn } from '@/lib/utils';
import { Button } from '@/components/ui/button';

interface ScrollerContextValue {
  viewportRef: React.RefObject<HTMLDivElement>;
  isAtBottom: boolean;
  scrollToEnd: (behavior?: ScrollBehavior) => void;
  notifyContentMutated: () => void;
}

const ScrollerContext = React.createContext<ScrollerContextValue>({
  viewportRef: { current: null },
  isAtBottom: true,
  scrollToEnd: () => undefined,
  notifyContentMutated: () => undefined,
});

export function MessageScrollerProvider({
  autoScroll = true,
  children,
}: {
  autoScroll?: boolean;
  children: React.ReactNode;
}) {
  const viewportRef = React.useRef<HTMLDivElement>(null);
  const pinnedRef = React.useRef(true);
  const [isAtBottom, setIsAtBottom] = React.useState(true);

  const scrollToEnd = React.useCallback((behavior: ScrollBehavior = 'smooth') => {
    const el = viewportRef.current;
    if (!el) {
      return;
    }
    pinnedRef.current = true;
    setIsAtBottom(true);
    el.scrollTo({ top: el.scrollHeight, behavior });
  }, []);

  const notifyContentMutated = React.useCallback(() => {
    const el = viewportRef.current;
    if (!el || !autoScroll || !pinnedRef.current) {
      return;
    }
    el.scrollTop = el.scrollHeight;
  }, [autoScroll]);

  React.useEffect(() => {
    const el = viewportRef.current;
    if (!el) {
      return undefined;
    }
    const onScroll = () => {
      const distance = el.scrollHeight - el.scrollTop - el.clientHeight;
      const nearBottom = distance <= 48;
      pinnedRef.current = nearBottom;
      setIsAtBottom(nearBottom);
    };
    el.addEventListener('scroll', onScroll, { passive: true });
    return () => el.removeEventListener('scroll', onScroll);
  }, []);

  return (
    <ScrollerContext.Provider value={{ viewportRef, isAtBottom, scrollToEnd, notifyContentMutated }}>
      {children}
    </ScrollerContext.Provider>
  );
}

export function MessageScroller({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return <div data-slot="message-scroller" className={cn('relative flex flex-1 min-h-0 flex-col', className)} {...props} />;
}

export function MessageScrollerViewport({ className, children, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  const { viewportRef, notifyContentMutated } = React.useContext(ScrollerContext);

  React.useEffect(() => {
    notifyContentMutated();
  });

  return (
    <div
      ref={viewportRef}
      data-slot="message-scroller-viewport"
      className={cn('flex-1 overflow-y-auto px-4 py-4', className)}
      {...props}
    >
      {children}
    </div>
  );
}

export function MessageScrollerContent({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return <div data-slot="message-scroller-content" className={cn('mx-auto flex w-full max-w-3xl flex-col gap-5', className)} {...props} />;
}

export function MessageScrollerItem({
  messageId,
  scrollAnchor,
  className,
  ...props
}: React.HTMLAttributes<HTMLDivElement> & { messageId: string; scrollAnchor?: boolean }) {
  return (
    <div
      data-slot="message-scroller-item"
      data-message-id={messageId}
      data-scroll-anchor={scrollAnchor ? 'true' : undefined}
      className={cn('flex flex-col', className)}
      {...props}
    />
  );
}

export function MessageScrollerButton({ className }: { className?: string }) {
  const { isAtBottom, scrollToEnd } = React.useContext(ScrollerContext);
  if (isAtBottom) {
    return null;
  }
  return (
    <div className={cn('pointer-events-none absolute bottom-3 left-0 right-0 flex justify-center', className)}>
      <Button
        variant="outline"
        size="sm"
        onClick={() => scrollToEnd('smooth')}
        className="pointer-events-auto rounded-full shadow-mf"
      >
        <ArrowDown data-icon="inline-start" />
        回到底部
      </Button>
    </div>
  );
}
