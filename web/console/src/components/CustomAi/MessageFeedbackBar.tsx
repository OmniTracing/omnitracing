import * as React from 'react';
import { Check, Copy, ThumbsDown, ThumbsUp } from 'lucide-react';
import { submitChatFeedback, type ChatFeedbackType } from '@/services/customAi';
import { Button } from '@/components/ui/button';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';

export interface MessageFeedbackBarProps {
  plainText: string;
  messageId: string;
  sessionId: number | null;
  currentUser: string;
  currentFeedback?: ChatFeedbackType;
  onFeedbackRecorded: (messageId: string, type: ChatFeedbackType) => void;
}

function CopyTextButton({ plainText }: { plainText: string }) {
  const [copied, setCopied] = React.useState(false);
  if (!plainText) {
    return null;
  }
  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(plainText);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1600);
    } catch (err) {
      console.warn('[Davis] copy failed', err);
    }
  };
  return (
    <Button variant="ghost" size="sm" onClick={() => void handleCopy()} className="h-6 px-2 text-muted-foreground">
      {copied ? <Check data-icon="inline-start" className="text-success" /> : <Copy data-icon="inline-start" />}
      {copied ? '已复制' : '复制'}
    </Button>
  );
}

function DislikeFeedbackPopover({
  disabled,
  active,
  onSubmit,
}: {
  disabled: boolean;
  active: boolean;
  onSubmit: (note: string) => Promise<void>;
}) {
  const [open, setOpen] = React.useState(false);
  const [note, setNote] = React.useState('');

  const handleConfirm = async () => {
    await onSubmit(note);
    setOpen(false);
    setNote('');
  };

  return (
    <Popover open={open} onOpenChange={setOpen}>
      <PopoverTrigger>
        <Button variant={active ? 'secondary' : 'ghost'} size="icon-sm" disabled={disabled} aria-label="需改进" className="size-6">
          <ThumbsDown className={active ? 'text-destructive' : 'text-muted-foreground'} />
        </Button>
      </PopoverTrigger>
      <PopoverContent align="start" side="top" className="flex flex-col gap-2">
        <span className="text-xs font-medium text-foreground">补充反馈（帮助优化排障准确性）</span>
        <textarea
          rows={3}
          value={note}
          onChange={(e) => setNote(e.target.value)}
          placeholder="例如：指标选错组、未定位到真实下游 Span…"
          className="w-full resize-none rounded-md border border-input bg-background p-2 text-xs text-foreground placeholder:text-muted-foreground focus:border-primary focus:outline-none"
        />
        <div className="flex justify-end gap-1.5">
          <Button variant="outline" size="sm" onClick={() => setOpen(false)}>
            取消
          </Button>
          <Button variant="default" size="sm" disabled={disabled} onClick={() => void handleConfirm()}>
            提交反馈
          </Button>
        </div>
      </PopoverContent>
    </Popover>
  );
}

export function MessageFeedbackBar({
  plainText,
  messageId,
  sessionId,
  currentUser,
  currentFeedback,
  onFeedbackRecorded,
}: MessageFeedbackBarProps) {
  const [submitting, setSubmitting] = React.useState(false);
  const canRate = Boolean(messageId && sessionId);

  const sendFeedback = async (type: ChatFeedbackType, content?: string) => {
    if (!canRate || !sessionId || submitting || currentFeedback === type) {
      return;
    }
    setSubmitting(true);
    try {
      await submitChatFeedback({
        messageId,
        sessionId,
        feedbackType: type,
        feedbackContent: content?.trim() || undefined,
        feedbackUser: currentUser,
      });
      onFeedbackRecorded(messageId, type);
    } catch (err) {
      console.warn('[Davis] submit feedback failed', err);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="flex items-center gap-1 pt-0.5">
      <CopyTextButton plainText={plainText} />
      {canRate && (
        <>
          <Button
            variant={currentFeedback === 'LIKE' ? 'secondary' : 'ghost'}
            size="icon-sm"
            disabled={submitting || currentFeedback === 'LIKE'}
            onClick={() => void sendFeedback('LIKE')}
            aria-label="有帮助"
            className="size-6"
          >
            <ThumbsUp className={currentFeedback === 'LIKE' ? 'text-primary' : 'text-muted-foreground'} />
          </Button>
          <DislikeFeedbackPopover
            disabled={submitting || currentFeedback === 'DISLIKE'}
            active={currentFeedback === 'DISLIKE'}
            onSubmit={(note) => sendFeedback('DISLIKE', note)}
          />
        </>
      )}
    </div>
  );
}
