import * as React from 'react';
import { useHistory, useLocation } from 'react-router-dom';
import {
  ArrowUp,
  Bot,
  Compass,
  History,
  Maximize2,
  Minimize2,
  Plus,
  Sparkles,
  Square,
  X,
} from 'lucide-react';
import { CommonStateContext } from '@/App';
import p1 from '@/components/ChatAi/p1.png';
import { cn } from '@/lib/utils';
import { Avatar, AvatarFallback, AvatarImage } from '@/components/ui/avatar';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Empty, EmptyContent, EmptyDescription, EmptyHeader, EmptyMedia, EmptyTitle } from '@/components/ui/empty';
import { InputGroup, InputGroupAddon, InputGroupTextarea } from '@/components/ui/input-group';
import {
  MessageScroller,
  MessageScrollerButton,
  MessageScrollerContent,
  MessageScrollerItem,
  MessageScrollerProvider,
  MessageScrollerViewport,
} from '@/components/ui/message-scroller';
import { Bubble, BubbleContent, Message, MessageAvatar, MessageContent, MessageFooter, MessageHeader } from '@/components/ui/message';
import {
  Attachment,
  AttachmentAction,
  AttachmentActions,
  AttachmentContent,
  AttachmentDescription,
  AttachmentGroup,
  AttachmentMedia,
  AttachmentTitle,
} from '@/components/ui/attachment';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from '@/components/ui/sheet';
import { DavisMarkdown } from './DavisMarkdown';
import { FloatingAgentOrb } from './FloatingAgentOrb';
import { MessageFeedbackBar } from './MessageFeedbackBar';
import { detectConsolePageContext, getStarterSuggestions } from './pageContext';
import { SessionSidebar } from './SessionSidebar';
import { TraceActivityBlock } from './TraceActivityBlock';
import { extractPlainTextFromTurn } from './turnReducer';
import type { ChatTurn, DetectedPageContext, FeedbackMap, StarterSuggestion } from './types';
import { useDavisWorkspace } from './useDavisWorkspace';

const MIN_SHEET_WIDTH = 440;
const MAX_SHEET_WIDTH = 900;
const DEFAULT_SHEET_WIDTH = 540;

function useResizableWidth() {
  const [width, setWidth] = React.useState(DEFAULT_SHEET_WIDTH);
  const draggingRef = React.useRef(false);

  const onMouseDown = React.useCallback(
    (e: React.MouseEvent) => {
      e.preventDefault();
      draggingRef.current = true;
      const startX = e.clientX;
      const startW = width;
      const onMove = (ev: MouseEvent) => {
        if (!draggingRef.current) return;
        setWidth(Math.min(MAX_SHEET_WIDTH, Math.max(MIN_SHEET_WIDTH, startW + (startX - ev.clientX))));
      };
      const onUp = () => {
        draggingRef.current = false;
        window.removeEventListener('mousemove', onMove);
        window.removeEventListener('mouseup', onUp);
      };
      window.addEventListener('mousemove', onMove);
      window.addEventListener('mouseup', onUp);
    },
    [width],
  );

  return { width, onMouseDown };
}

function WelcomeStarterView({
  suggestions,
  onPick,
}: {
  suggestions: StarterSuggestion[];
  onPick: (prompt: string) => void;
}) {
  return (
    <Empty className="my-auto py-10">
      <EmptyHeader>
        <EmptyMedia variant="icon">
          <Sparkles />
        </EmptyMedia>
        <EmptyTitle>Davis 可观测 SRE 智能体</EmptyTitle>
        <EmptyDescription>
          基于 Google ADK + 15 项可观测 MCP 工具与语义指标元数据，支持故障根因定界、调用链 N+1 诊断与日志穿透。
        </EmptyDescription>
      </EmptyHeader>
      <EmptyContent className="max-w-xl">
        <div className="grid grid-cols-1 gap-2 text-left">
          {suggestions.map((item) => (
            <button
              key={item.title}
              type="button"
              onClick={() => onPick(item.prompt)}
              className="flex flex-col gap-1 rounded-lg border border-border bg-card p-3 text-left transition-colors hover:border-primary/50 hover:bg-accent/60"
            >
              <span className="text-xs font-semibold text-foreground">{item.title}</span>
              <span className="text-xs text-muted-foreground">{item.description}</span>
            </button>
          ))}
        </div>
      </EmptyContent>
    </Empty>
  );
}

function AssistantPartsView({
  turn,
  onNavigateEntity,
}: {
  turn: ChatTurn;
  onNavigateEntity: (url: string) => void;
}) {
  return (
    <>
      {turn.parts.length === 0 && turn.isStreaming && (
        <div className="px-1 py-1 text-xs font-medium shimmer">正在连接可观测工具链分析现场…</div>
      )}
      {turn.parts.map((part) =>
        part.kind === 'trace' ? (
          <TraceActivityBlock key={part.id} tools={part.tools} reasoning={part.reasoning} />
        ) : (
          <Bubble key={part.id} variant="outline" align="start" className="w-full">
            <BubbleContent>
              <DavisMarkdown content={part.text} onNavigateEntity={onNavigateEntity} />
            </BubbleContent>
          </Bubble>
        ),
      )}
    </>
  );
}

function ConversationTurnRow({
  turn,
  currentUser,
  sessionId,
  feedbackMap,
  onFeedbackRecorded,
  onNavigateEntity,
}: {
  turn: ChatTurn;
  currentUser: string;
  sessionId: number | null;
  feedbackMap: FeedbackMap;
  onFeedbackRecorded: (mid: string, type: 'LIKE' | 'DISLIKE') => void;
  onNavigateEntity: (url: string) => void;
}) {
  const plainText = extractPlainTextFromTurn(turn);
  if (turn.role === 'user') {
    return (
      <Message align="end">
        <MessageContent align="end">
          <Bubble variant="default" align="end">
            <BubbleContent className="whitespace-pre-wrap">{plainText}</BubbleContent>
          </Bubble>
        </MessageContent>
      </Message>
    );
  }

  return (
    <Message align="start">
      <MessageAvatar>
        <Avatar>
          <AvatarImage src={p1} alt="Davis" />
          <AvatarFallback>DV</AvatarFallback>
        </Avatar>
      </MessageAvatar>
      <MessageContent align="start">
        <MessageHeader>
          <span>Davis SRE Agent</span>
          <Badge variant="secondary">ADK · MCP</Badge>
        </MessageHeader>
        <AssistantPartsView turn={turn} onNavigateEntity={onNavigateEntity} />
        {!turn.isStreaming && (plainText || turn.backendMessageId) && (
          <MessageFooter>
            <MessageFeedbackBar
              plainText={plainText}
              messageId={turn.backendMessageId}
              sessionId={sessionId}
              currentUser={currentUser}
              currentFeedback={turn.backendMessageId ? feedbackMap[turn.backendMessageId] : undefined}
              onFeedbackRecorded={onFeedbackRecorded}
            />
          </MessageFooter>
        )}
      </MessageContent>
    </Message>
  );
}

function ContextAttachmentChip({
  context,
  onDismiss,
}: {
  context: DetectedPageContext;
  onDismiss: () => void;
}) {
  return (
    <AttachmentGroup>
      <Attachment state="done">
        <AttachmentMedia>
          <Compass />
        </AttachmentMedia>
        <AttachmentContent>
          <AttachmentTitle>{context.label}</AttachmentTitle>
          {context.detail && <AttachmentDescription>· {context.detail}</AttachmentDescription>}
        </AttachmentContent>
        <AttachmentActions>
          <AttachmentAction onClick={onDismiss} aria-label="移除当前页面上下文">
            <X />
          </AttachmentAction>
        </AttachmentActions>
      </Attachment>
    </AttachmentGroup>
  );
}

function ComposerBar({
  fullscreen,
  streaming,
  activeContext,
  onDismissContext,
  onSubmit,
  onStop,
}: {
  fullscreen: boolean;
  streaming: boolean;
  activeContext: DetectedPageContext | null;
  onDismissContext: () => void;
  onSubmit: (text: string) => void;
  onStop: () => void;
}) {
  const [draft, setDraft] = React.useState('');

  const submitCurrent = () => {
    const clean = draft.trim();
    if (!clean || streaming) return;
    setDraft('');
    onSubmit(clean);
  };

  return (
    <div className="border-t border-border bg-background/95 px-4 py-3">
      <div className={cn('mx-auto flex w-full flex-col gap-2', fullscreen ? 'max-w-4xl' : 'max-w-none')}>
        {activeContext && <ContextAttachmentChip context={activeContext} onDismiss={onDismissContext} />}
        <InputGroup>
          <InputGroupTextarea
            rows={2}
            value={draft}
            onChange={(e) => setDraft(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
                e.preventDefault();
                submitCurrent();
              }
            }}
            placeholder="输入排障问题，如：定位故障根因、分析服务 HTTP 错误率与慢链路（Enter 发送，Shift+Enter 换行）"
          />
          <InputGroupAddon>
            <span className="text-xs text-muted-foreground">DeepSeek · Observability MCP · 14 组语义指标元数据</span>
            {streaming ? (
              <Button variant="destructive" size="sm" onClick={onStop}>
                <Square data-icon="inline-start" />
                停止生成
              </Button>
            ) : (
              <Button variant="default" size="sm" disabled={!draft.trim()} onClick={submitCurrent}>
                <ArrowUp data-icon="inline-start" />
                发送
              </Button>
            )}
          </InputGroupAddon>
        </InputGroup>
      </div>
    </div>
  );
}

function HistoryPopoverButton({
  open,
  onOpenChange,
  ws,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  ws: ReturnType<typeof useDavisWorkspace>;
}) {
  return (
    <Popover open={open} onOpenChange={onOpenChange}>
      <PopoverTrigger>
        <Button variant="ghost" size="icon-sm" aria-label="历史排障会话" title="历史排障会话">
          <History />
        </Button>
      </PopoverTrigger>
      <PopoverContent align="end" side="bottom" className="w-80 overflow-hidden p-0">
        <SessionSidebar
          className="max-h-96 bg-popover"
          sessions={ws.sessions}
          loading={ws.sessionsLoading}
          currentSessionId={ws.currentSessionId}
          onSelectSession={(sid) => {
            onOpenChange(false);
            void ws.selectSession(sid);
          }}
          onNewSession={() => {
            onOpenChange(false);
            ws.startNewSession();
          }}
          onRenameSession={ws.renameSession}
          onDeleteSession={ws.removeSession}
        />
      </PopoverContent>
    </Popover>
  );
}

function DrawerHeaderActions({
  fullscreen,
  historyOpen,
  setHistoryOpen,
  onToggleFullscreen,
  onClose,
  ws,
}: {
  fullscreen: boolean;
  historyOpen: boolean;
  setHistoryOpen: (open: boolean) => void;
  onToggleFullscreen: () => void;
  onClose: () => void;
  ws: ReturnType<typeof useDavisWorkspace>;
}) {
  return (
    <div className="flex shrink-0 items-center gap-1">
      <Button variant="ghost" size="sm" onClick={ws.startNewSession} title="开启新排障对话">
        <Plus data-icon="inline-start" />
        新对话
      </Button>
      {!fullscreen && <HistoryPopoverButton open={historyOpen} onOpenChange={setHistoryOpen} ws={ws} />}
      <Button
        variant="ghost"
        size="icon-sm"
        onClick={onToggleFullscreen}
        aria-label={fullscreen ? '退出全屏' : '全屏展开'}
        title={fullscreen ? '退出全屏（还原右侧抽屉）' : '全屏展开工作台'}
      >
        {fullscreen ? <Minimize2 /> : <Maximize2 />}
      </Button>
      <Button variant="ghost" size="icon-sm" onClick={onClose} aria-label="关闭抽屉" title="关闭">
        <X />
      </Button>
    </div>
  );
}

const CustomAi: React.FC = () => {
  const commonState = React.useContext(CommonStateContext);
  const currentUser = commonState?.profile?.username || 'admin';
  const location = useLocation();
  const history = useHistory();

  const [fullscreen, setFullscreen] = React.useState(false);
  const [dismissedSig, setDismissedSig] = React.useState('');
  const [historyOpen, setHistoryOpen] = React.useState(false);
  const { width, onMouseDown } = useResizableWidth();

  const rawPageCtx = React.useMemo(
    () => detectConsolePageContext(location.pathname, location.search),
    [location.pathname, location.search],
  );
  const activeContext = rawPageCtx && rawPageCtx.signature !== dismissedSig ? rawPageCtx : null;
  const suggestions = React.useMemo(() => getStarterSuggestions(activeContext), [activeContext]);
  const ws = useDavisWorkspace(currentUser, activeContext);

  React.useEffect(() => {
    if (!ws.open) {
      setFullscreen(false);
      setHistoryOpen(false);
    }
  }, [ws.open]);

  const handleNavigateEntity = React.useCallback(
    (targetUrl: string) => {
      if (fullscreen) setFullscreen(false);
      history.push(targetUrl);
    },
    [fullscreen, history],
  );

  return (
    <>
      <FloatingAgentOrb
        open={ws.open}
        streaming={ws.streaming}
        contextLabel={activeContext?.label}
        onOpen={() => {
          setFullscreen(false);
          ws.setOpen(true);
        }}
      />

      <Sheet open={ws.open} onOpenChange={ws.setOpen}>
        <SheetContent
          showBackdrop
          style={{
            width: fullscreen ? '100vw' : `${width}px`,
            maxWidth: fullscreen ? '100vw' : '92vw',
          }}
          className={cn(fullscreen && 'border-l-0')}
        >
          {!fullscreen && (
            <div
              onMouseDown={onMouseDown}
              title="拖拽调整抽屉宽度"
              className="absolute inset-y-0 left-0 w-1.5 cursor-col-resize transition-colors hover:bg-primary/40"
            />
          )}

          <SheetHeader>
            <div className="flex min-w-0 items-center gap-2">
              <div className="flex size-7 shrink-0 items-center justify-center rounded-md bg-primary/10 text-primary">
                <Bot className="size-4" />
              </div>
              <div className="flex min-w-0 flex-col">
                <SheetTitle className="truncate">Davis 可观测 SRE 智能体</SheetTitle>
                <SheetDescription className="truncate">Google ADK · 语义指标元数据 · 实时根因诊断</SheetDescription>
              </div>
            </div>

            <DrawerHeaderActions
              fullscreen={fullscreen}
              historyOpen={historyOpen}
              setHistoryOpen={setHistoryOpen}
              onToggleFullscreen={() => setFullscreen((v) => !v)}
              onClose={() => ws.setOpen(false)}
              ws={ws}
            />
          </SheetHeader>

          <div className="flex min-h-0 flex-1">
            {fullscreen && (
              <SessionSidebar
                className="w-64 shrink-0 border-r border-border"
                sessions={ws.sessions}
                loading={ws.sessionsLoading}
                currentSessionId={ws.currentSessionId}
                onSelectSession={(sid) => void ws.selectSession(sid)}
                onNewSession={ws.startNewSession}
                onRenameSession={ws.renameSession}
                onDeleteSession={ws.removeSession}
              />
            )}

            <div className="flex min-w-0 flex-1 flex-col">
              <MessageScrollerProvider autoScroll>
                <MessageScroller>
                  <MessageScrollerViewport>
                    <MessageScrollerContent className={cn(fullscreen ? 'max-w-4xl' : 'max-w-none')}>
                      {ws.turns.length === 0 ? (
                        <WelcomeStarterView suggestions={suggestions} onPick={(prompt) => void ws.sendPrompt(prompt)} />
                      ) : (
                        ws.turns.map((turn) => (
                          <MessageScrollerItem key={turn.id} messageId={turn.id} scrollAnchor={turn.role === 'user'}>
                            <ConversationTurnRow
                              turn={turn}
                              currentUser={currentUser}
                              sessionId={ws.currentSessionId}
                              feedbackMap={ws.feedbackMap}
                              onFeedbackRecorded={ws.recordFeedback}
                              onNavigateEntity={handleNavigateEntity}
                            />
                          </MessageScrollerItem>
                        ))
                      )}
                    </MessageScrollerContent>
                  </MessageScrollerViewport>
                  <MessageScrollerButton />
                </MessageScroller>
              </MessageScrollerProvider>

              <ComposerBar
                fullscreen={fullscreen}
                streaming={ws.streaming}
                activeContext={activeContext}
                onDismissContext={() => rawPageCtx && setDismissedSig(rawPageCtx.signature)}
                onSubmit={(text) => void ws.sendPrompt(text)}
                onStop={ws.stopStreaming}
              />
            </div>
          </div>
        </SheetContent>
      </Sheet>
    </>
  );
};

export default CustomAi;
