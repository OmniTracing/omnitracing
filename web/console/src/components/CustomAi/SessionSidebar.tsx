import * as React from 'react';
import dayjs from 'dayjs';
import { Check, MessageSquare, Pencil, Plus, Search, Trash2, X } from 'lucide-react';
import type { IAiSession } from '@/services/customAi';
import { cn } from '@/lib/utils';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/empty';

export interface SessionSidebarProps {
  sessions: IAiSession[];
  loading: boolean;
  currentSessionId: number | null;
  onSelectSession: (sessionId: number) => void;
  onNewSession: () => void;
  onRenameSession: (sessionId: number, title: string) => Promise<void>;
  onDeleteSession: (sessionId: number) => Promise<void>;
  className?: string;
}

function formatTime(raw: string): string {
  const d = dayjs(raw);
  if (!d.isValid()) {
    return '';
  }
  return d.isSame(dayjs(), 'day') ? d.format('HH:mm') : d.format('MM-DD');
}

function RenameInlineBox({
  initialTitle,
  onCommit,
  onCancel,
}: {
  initialTitle: string;
  onCommit: (nextTitle: string) => void;
  onCancel: () => void;
}) {
  const [draft, setDraft] = React.useState(initialTitle);
  return (
    <div className="flex items-center gap-1 rounded-md border border-primary bg-background px-2 py-1.5">
      <input
        autoFocus
        value={draft}
        onChange={(e) => setDraft(e.target.value)}
        onKeyDown={(e) => {
          if (e.key === 'Enter') onCommit(draft.trim());
          if (e.key === 'Escape') onCancel();
        }}
        className="min-w-0 flex-1 bg-transparent text-xs text-foreground focus:outline-none"
      />
      <Button variant="ghost" size="icon-sm" onClick={() => onCommit(draft.trim())} aria-label="确认重命名">
        <Check className="text-success" />
      </Button>
      <Button variant="ghost" size="icon-sm" onClick={onCancel} aria-label="取消重命名">
        <X />
      </Button>
    </div>
  );
}

function SessionRowActions({ onEdit, onDelete }: { onEdit: () => void; onDelete: () => void }) {
  return (
    <div className="hidden shrink-0 items-center gap-0.5 group-hover:flex" onClick={(e) => e.stopPropagation()}>
      <button
        type="button"
        onClick={onEdit}
        aria-label="重命名会话"
        className="inline-flex size-6 items-center justify-center rounded text-muted-foreground hover:bg-background hover:text-foreground"
      >
        <Pencil className="size-3" />
      </button>
      <button
        type="button"
        onClick={onDelete}
        aria-label="删除会话"
        className="inline-flex size-6 items-center justify-center rounded text-muted-foreground hover:bg-destructive/10 hover:text-destructive"
      >
        <Trash2 className="size-3" />
      </button>
    </div>
  );
}

function SessionRow({
  item,
  active,
  onSelect,
  onRename,
  onDelete,
}: {
  item: IAiSession;
  active: boolean;
  onSelect: () => void;
  onRename: (nextTitle: string) => Promise<void>;
  onDelete: () => Promise<void>;
}) {
  const [editing, setEditing] = React.useState(false);
  const title = item.title || '新会话';

  if (editing) {
    return (
      <RenameInlineBox
        initialTitle={title}
        onCancel={() => setEditing(false)}
        onCommit={(clean) => {
          setEditing(false);
          if (clean && clean !== item.title) void onRename(clean);
        }}
      />
    );
  }

  return (
    <div
      onClick={onSelect}
      className={cn(
        'group flex cursor-pointer items-center justify-between gap-2 rounded-md px-2.5 py-2 text-xs transition-colors',
        active ? 'bg-primary/10 text-primary font-medium' : 'text-foreground hover:bg-accent',
      )}
    >
      <div className="flex min-w-0 flex-1 items-center gap-2">
        <MessageSquare className="size-3.5 shrink-0 text-muted-foreground" />
        <span className="truncate">{title}</span>
      </div>
      <span className="shrink-0 text-xs text-muted-foreground group-hover:hidden">{formatTime(item.createdAt)}</span>
      <SessionRowActions onEdit={() => setEditing(true)} onDelete={() => void onDelete()} />
    </div>
  );
}

export function SessionSidebar({
  sessions,
  loading,
  currentSessionId,
  onSelectSession,
  onNewSession,
  onRenameSession,
  onDeleteSession,
  className,
}: SessionSidebarProps) {
  const [keyword, setKeyword] = React.useState('');
  const filtered = React.useMemo(() => {
    const q = keyword.trim().toLowerCase();
    return q ? sessions.filter((s) => (s.title || '').toLowerCase().includes(q)) : sessions;
  }, [sessions, keyword]);

  return (
    <aside className={cn('flex h-full flex-col gap-2 bg-muted/30 p-3', className)}>
      <Button variant="default" size="sm" onClick={onNewSession} className="w-full justify-center">
        <Plus data-icon="inline-start" />
        新建排障会话
      </Button>
      <div className="flex items-center gap-1.5 rounded-md border border-input bg-background px-2.5 py-1.5">
        <Search className="size-3.5 shrink-0 text-muted-foreground" />
        <input
          value={keyword}
          onChange={(e) => setKeyword(e.target.value)}
          placeholder="搜索历史排障记录…"
          className="min-w-0 flex-1 bg-transparent text-xs text-foreground placeholder:text-muted-foreground focus:outline-none"
        />
      </div>
      <div className="flex flex-1 flex-col gap-1 overflow-y-auto pr-0.5">
        {loading ? (
          <div className="flex flex-col gap-2 pt-2">
            <Skeleton className="h-8 w-full" />
            <Skeleton className="h-8 w-full" />
            <Skeleton className="h-8 w-4/5" />
          </div>
        ) : filtered.length === 0 ? (
          <p className="m-0 py-8 text-center text-xs text-muted-foreground">暂无匹配的会话记录</p>
        ) : (
          filtered.map((item) => (
            <SessionRow
              key={item.sessionId}
              item={item}
              active={currentSessionId === item.sessionId}
              onSelect={() => onSelectSession(item.sessionId)}
              onRename={(title) => onRenameSession(item.sessionId, title)}
              onDelete={() => onDeleteSession(item.sessionId)}
            />
          ))
        )}
      </div>
    </aside>
  );
}
