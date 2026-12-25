import React, { useState, useEffect, useRef, useCallback, useContext } from 'react';
import { Drawer, Button, Tooltip, Dropdown, Input, Spin, Empty, Popover, message as antdMessage } from 'antd';
import {
  CloseOutlined,
  PlusOutlined,
  HistoryOutlined,
  DeleteOutlined,
  EditOutlined,
  CheckOutlined,
  LikeOutlined,
  LikeFilled,
  DislikeOutlined,
  DislikeFilled,
  CopyOutlined,
} from '@ant-design/icons';
import dayjs from 'dayjs';
import { ChatList, ChatSender, ChatMessage, type TdChatSenderParams, ChatMessagesData } from '@tdesign-react/chat';
import { useChat } from '@tdesign-react/chat';
import '@tdesign-react/chat/es/style';
import { CommonStateContext } from '@/App';
import {
  getAiSessionPage,
  getAiMessagePage,
  deleteAiMessage,
  deleteAiSession,
  deleteAiSessionMessages,
  createAiSession,
  updateAiSession,
  getIncidentAnalysisStatus,
  submitIncidentAnalysis,
  submitChatFeedback,
  type IAiSession,
  type IAiMessage,
  type ChatFeedbackType,
} from '@/services/customAi';
import styles from './index.module.less';
// 复用 ChatAi 目录下的智能体图标,保持 header 入口视觉一致
import p1 from '@/components/ChatAi/p1.png';

/** 会话名最大长度,超出截断并加省略号 */
const SESSION_TITLE_MAX_LEN = 15;
const buildSessionTitle = (content: string): string => {
  const text = (content || '').trim().replace(/\s+/g, ' ');
  if (!text) return '新会话';
  return text.length > SESSION_TITLE_MAX_LEN ? `${text.slice(0, SESSION_TITLE_MAX_LEN)}…` : text;
};

/**
 * 触发事件 payload(对齐 ChatAi)
 * - sessionId:可选,URL 带入时指定当前会话
 * - fromLink:可选,为 true 时表示“从链接触发”,需额外去拉故障分析状态
 */
interface ISendPromptEventDetail {
  prompt: string;
  incidentId?: string;
  sessionId?: number | string;
  fromLink?: boolean;
}

const MIN_WIDTH = 360;
const MAX_WIDTH = 1200;
const DEFAULT_WIDTH = 720;

const formatSessionTime = (createdAt: string): string => {
  const d = dayjs(createdAt);
  const now = dayjs();
  if (d.isSame(now, 'day')) return d.format('HH:mm');
  return d.format('MM-DD HH:mm');
};

/**
 * 欢迎消息(空会话时展示)
 * 抽成模块级常量,保证引用稳定,方便 handleClear/新建会话 后重新灌入
 */
const DEFAULT_MESSAGES: ChatMessagesData[] = [
  {
    id: 'welcome',
    role: 'assistant',
    content: [
      {
        type: 'text',
        status: 'complete',
        data: '你好！我是 可观测 智能助手，有什么可以帮助你的吗？',
      },
      // {
      //   type: 'suggestion',
      //   status: 'complete',
      //   data: [
      //     {
      //       title: '可观测 是什么？',
      //       prompt: '请介绍一下 可观测 设计体系',
      //     },
      //     {
      //       title: '如何快速接入？',
      //       prompt: '如何快速开始接入可观测？',
      //     },
      //     {
      //       title: '有哪些功能？',
      //       prompt: '可观测 提供了哪些常用功能？',
      //     },
      //   ],
      // },
    ],
  },
] as any;

/**
 * 从一条 assistant 消息中解析后端真实的 messageId
 *
 * 场景区分:
 * - 历史会话:handlePickHistory / loadSessionMessages 里直接把 messageId 写进了 message.id,
 *   取 message.id 即可
 * - 正在 ask 的会话:message.id 是 chat-engine 生成的临时 id(uuid),真实 messageId 会通过
 *   AG-UI 的 CUSTOM 事件 { name: 'MESSAGE_SAVED', value: { messageId, sessionId } } 送来,
 *   经 AGUIAdapter 的 handleCustomEvent 转成一条 content:
 *     { type: 'custom', data: { name: 'MESSAGE_SAVED', value: { messageId, sessionId } } }
 *   追加到当前 assistant 消息的 content 数组里,这里遍历取出即可
 *
 * 优先取 content 中的 MESSAGE_SAVED,拿不到再回退 message.id;仍拿不到或值是纯数字/字符串的
 * 临时 id(比如 'welcome')时返回空串,由调用方决定是否展示反馈按钮
 */
const resolveBackendMessageId = (message: any): string => {
  const contentList: any[] = Array.isArray(message?.content) ? message.content : [];
  for (const item of contentList) {
    if (item?.type !== 'custom') continue;
    const data = item?.data;
    if (data?.name === 'MESSAGE_SAVED') {
      const mid = data?.value?.messageId;
      if (mid != null && mid !== '') return String(mid);
    }
  }
  const fallback = message?.id;
  return fallback != null ? String(fallback) : '';
};

/**
 * 单条 AI 消息的反馈操作栏(点赞 / 点踩)
 * 通过 slot="actionbar" 插入到 t-chat-item 内置的操作栏槽位
 * - 点赞:直接提交 feedbackType=LIKE
 * - 点踩:Popover 里让用户填写补充说明(可选),再提交 feedbackType=DISLIKE
 * - 已反馈:按钮高亮 + 禁止再次触发,防止重复提交
 */
interface IMessageFeedbackProps {
  messageId: string;
  sessionId: number;
  feedbackUser: string;
  currentType?: ChatFeedbackType;
  onFeedback: (messageId: string, type: ChatFeedbackType) => void;
  /** 该消息的纯文本正文(供"复制"按钮使用);为空时复制按钮 disabled */
  plainText?: string;
  /** 是否展示复制按钮(默认 true) */
  showCopy?: boolean;
  /** 是否展示点赞/点踩按钮(默认 true);无后端 messageId 时应传 false */
  showFeedback?: boolean;
  /**
   * 是否对"反馈"按钮做首次脉冲引导动画
   * - 由外层根据"应用生命周期内是否已引导过"决定(localStorage 记忆)
   * - true 时给按钮加 .msgFeedbackPulse 类,持续 ~4.5s 后自动关闭
   */
  highlightGuide?: boolean;
  /** 引导展示后回调外层(用于写入 localStorage 标记 "已引导") */
  onGuideShown?: () => void;
}

const MessageFeedback: React.FC<IMessageFeedbackProps> = ({
  messageId,
  sessionId,
  feedbackUser,
  currentType,
  onFeedback,
  plainText,
  showCopy = true,
  showFeedback = true,
  highlightGuide = false,
  onGuideShown,
}) => {
  const [dislikeOpen, setDislikeOpen] = useState(false);
  const [dislikeContent, setDislikeContent] = useState('');
  const [submitting, setSubmitting] = useState(false);
  /** \"已复制\" 反馈态,2s 后自动恢复 */
  const [copied, setCopied] = useState(false);
  /**
   * 首次引导脉冲态:mount 时若 highlightGuide=true 则打开,4.5s 后自动关闭
   * (与 CSS 里的 animation 3 次 * 1.5s = 4.5s 对齐)
   */
  const [pulsing, setPulsing] = useState<boolean>(highlightGuide);
  useEffect(() => {
    if (!highlightGuide) return;
    setPulsing(true);
    // 通知外层"已引导",外层负责写 localStorage 保证全局只引导一次
    onGuideShown?.();
    const t = window.setTimeout(() => setPulsing(false), 4600);
    return () => window.clearTimeout(t);
  }, [highlightGuide, onGuideShown]);

  /** 复制正文到剪贴板;优先用 navigator.clipboard,不可用时回退到 execCommand */
  const handleCopy = useCallback(async () => {
    const text = (plainText || '').trim();
    if (!text) return;
    try {
      if (navigator?.clipboard?.writeText) {
        await navigator.clipboard.writeText(text);
      } else {
        // 回退方案:创建临时 textarea + execCommand('copy')
        const ta = document.createElement('textarea');
        ta.value = text;
        ta.style.position = 'fixed';
        ta.style.opacity = '0';
        document.body.appendChild(ta);
        ta.select();
        document.execCommand('copy');
        document.body.removeChild(ta);
      }
      setCopied(true);
      antdMessage.success('已复制');
      window.setTimeout(() => setCopied(false), 2000);
    } catch (err) {
      console.warn('[CustomAi] copy failed', err);
      antdMessage.error('复制失败');
    }
  }, [plainText]);

  const doSubmit = useCallback(
    async (feedbackType: ChatFeedbackType, feedbackContent?: string) => {
      if (!messageId || !sessionId) return;
      setSubmitting(true);
      try {
        await submitChatFeedback({
          messageId,
          sessionId,
          feedbackType,
          feedbackContent,
          feedbackUser,
        });
        onFeedback(messageId, feedbackType);
        antdMessage.success(feedbackType === 'LIKE' ? '感谢你的反馈' : '已提交反馈');
        if (feedbackType === 'DISLIKE') {
          setDislikeOpen(false);
          setDislikeContent('');
        }
      } catch (err) {
        console.warn('[CustomAi] submit feedback failed', err);
        antdMessage.error('提交反馈失败');
      } finally {
        setSubmitting(false);
      }
    },
    [messageId, sessionId, feedbackUser, onFeedback],
  );

  const isLiked = currentType === 'LIKE';
  const isDisliked = currentType === 'DISLIKE';

  const handleLike = useCallback(() => {
    if (submitting || isLiked) return;
    doSubmit('LIKE');
  }, [doSubmit, submitting, isLiked]);

  const handleDislikeConfirm = useCallback(() => {
    doSubmit('DISLIKE', (dislikeContent || '').trim() || undefined);
  }, [doSubmit, dislikeContent]);

  const dislikeContentNode = (
    <div className={styles.dislikePopover}>
      <div className={styles.dislikePopoverTitle}>请告诉我们哪里可以改进(可选)</div>
      <Input.TextArea
        value={dislikeContent}
        onChange={(e) => setDislikeContent(e.target.value)}
        placeholder='比如:回答不准确、内容不完整、格式混乱等'
        autoSize={{ minRows: 3, maxRows: 6 }}
        maxLength={500}
      />
      <div className={styles.dislikePopoverFooter}>
        <Button
          size='small'
          onClick={() => {
            setDislikeOpen(false);
            setDislikeContent('');
          }}
        >
          取消
        </Button>
        <Button type='primary' size='small' loading={submitting} onClick={handleDislikeConfirm}>
          提交
        </Button>
      </div>
    </div>
  );

  return (
    <div slot='actionbar' className={styles.msgFeedback}>
      {showCopy && (
        <Tooltip title={copied ? '已复制' : '复制'} zIndex={1200}>
          <Button
            type='text'
            size='small'
            className={styles.msgFeedbackBtn}
            icon={<CopyOutlined />}
            onClick={handleCopy}
            disabled={!plainText || !plainText.trim()}
          />
        </Tooltip>
      )}
      {showFeedback && (
        <>
          <Tooltip title={isLiked ? '已点赞' : '点赞'} zIndex={1200}>
            <Button
              type='text'
              size='small'
              className={`${styles.msgFeedbackBtn} ${isLiked ? styles.msgFeedbackBtnLiked : ''}`}
              icon={isLiked ? <LikeFilled /> : <LikeOutlined />}
              onClick={handleLike}
              disabled={submitting || isDisliked}
            />
          </Tooltip>
          <Popover
            trigger='click'
            // 已点赞 / 已点踩 / 正在提交:强制关闭 Popover,防止点击 disabled 按钮时外层 trigger 仍然触发展开
            open={isLiked || isDisliked || submitting ? false : dislikeOpen}
            onOpenChange={(v) => {
              // 已经反馈过(点赞或点踩)或正在提交:不允许打开
              if (isLiked || isDisliked || submitting) {
                setDislikeOpen(false);
                return;
              }
              setDislikeOpen(v);
              if (!v) setDislikeContent('');
            }}
            content={dislikeContentNode}
            placement='bottomLeft'
            zIndex={1200}
            destroyTooltipOnHide
          >
            <Tooltip title={isDisliked ? '已点踩' : isLiked ? '已点赞' : '回答不好?点这里给我们反馈'} zIndex={1200}>
              <Button
                type='text'
                size='small'
                className={[
                  styles.msgFeedbackBtn,
                  isDisliked ? styles.msgFeedbackBtnDisliked : '',
                  // 只有"可点"态才应用 CTA 强化(避免已反馈/已点赞时按钮突兀)
                  !isDisliked && !isLiked && !submitting ? styles.msgFeedbackDislikeCta : '',
                  // 首次引导:仅在 CTA 态时脉冲
                  pulsing && !isDisliked && !isLiked && !submitting ? styles.msgFeedbackPulse : '',
                ]
                  .filter(Boolean)
                  .join(' ')}
                icon={isDisliked ? <DislikeFilled /> : <DislikeOutlined />}
                disabled={submitting || isLiked || isDisliked}
              >
                {/*
                  只在 CTA 态展示"反馈"文字标签;已点踩/点赞后收起,避免占地方
                  文字+图标双通道显著提升"这个按钮是用来提交反馈"的可发现性
                */}
                {!isDisliked && !isLiked && !submitting && <span className={styles.msgFeedbackBtnLabel}>反馈</span>}
              </Button>
            </Tooltip>
          </Popover>
        </>
      )}
    </div>
  );
};

const CustomAi: React.FC = () => {
  const { profile } = useContext(CommonStateContext) as any;
  const currentUser: string = profile?.username || 'unknown';

  const [visible, setVisible] = useState(false);
  /** Drawer 宽度,支持拖拽调整 */
  const [drawerWidth, setDrawerWidth] = useState(DEFAULT_WIDTH);

  /** 拖拽宽度相关 ref */
  const isDraggingRef = useRef(false);
  const startXRef = useRef(0);
  const startWidthRef = useRef(DEFAULT_WIDTH);

  const [inputValue, setInputValue] = useState('');

  /** 历史会话下拉菜单显隐(受控,方便选中后主动关闭) */
  const [historyOpen, setHistoryOpen] = useState(false);

  /** 历史会话列表 & 加载态 */
  const [sessions, setSessions] = useState<IAiSession[]>([]);
  const [historyLoading, setHistoryLoading] = useState(false);

  /** 正在重命名的会话 id + 输入框中的临时标题 */
  const [editingId, setEditingId] = useState<number | null>(null);
  const [editingTitle, setEditingTitle] = useState('');

  /** 当前会话 id;为空表示尚未开始或已"新建"  */
  const [currentSessionId, setCurrentSessionId] = useState<number | null>(null);
  /** 同步镜像 currentSessionId,供 onRequest 闭包里读到最新值 */
  const sessionIdRef = useRef<number | null>(null);
  /** 当前会话是否已经发过至少一次提问(用于判断是否需要用首条提问回填会话名) */
  const hasAskedRef = useRef(false);
  /** 当前会话内的消息 seqNo 计数(依据后端约定,线程内递增) */
  const seqNoRef = useRef(0);
  /** 是否已经默认选中过第一条会话(仅在首次打开抽屉时自动选中一次,避免用户新建/切换后被覆盖) */
  const hasAutoPickedRef = useRef(false);

  /**
   * 待注入的 msgType(仅“从链接触发”场景会写入,来自 /incident/analysis/status 接口的 actionType)
   * onRequest 首次发送时拼入 body,然后立即清空(一次性使用)
   * 枚举值:VIEW_RESULT / ATTACH_STREAM / NORMAL_CHAT
   */
  const pendingMsgTypeRef = useRef<string | null>(null);
  /**
   * 待注入的 incidentId(仅"从链接触发"场景会写入)
   * onRequest 首次发送时拼入 body.ext.incidentId,然后立即清空(一次性使用)
   */
  const pendingIncidentIdRef = useRef<string | null>(null);

  /**
   * 当前会话内每条 AI 消息的反馈状态(messageId → LIKE/DISLIKE)
   * - 提交成功后写入,用于按钮高亮回显,防止重复点击
   * - 切换/新建/清空会话时重置
   */
  const [feedbackMap, setFeedbackMap] = useState<Record<string, ChatFeedbackType>>({});
  const handleFeedbackDone = useCallback((mid: string, type: ChatFeedbackType) => {
    setFeedbackMap((prev) => ({ ...prev, [mid]: type }));
  }, []);
  // 使用 useChat Hook 创建聊天引擎
  // 后端返回的是标准 AG-UI 协议 SSE 事件流(RUN_STARTED / THINKING_* / TEXT_MESSAGE_* / RUN_FINISHED ...)
  // 开启 protocol: 'agui' 让 chat-engine 内置的 AGUIAdapter 自动把事件解析成 AIMessageContent
  // 组件会渲染出:思考过程(reasoning) + Markdown 正文,无需手动拼接增量文本
  const { chatEngine, messages, status } = useChat({
    defaultMessages: DEFAULT_MESSAGES,
    chatServiceConfig: {
      endpoint: '/api/observation/ai/chat/ask',
      stream: true,
      protocol: 'agui',
      /**
       * 数据转换:
       * 1. 若当前无 sessionId(新会话),先调 create 接口拿到 sessionId 再发
       * 2. 按 YAPI 277686 的定义拼装 body: { sessionId, sender, content }
       */
      onRequest: async (params) => {
        const content: string = (params?.content || params?.prompt || '').toString();
        let sid = sessionIdRef.current;
        if (!sid) {
          try {
            const res: any = await createAiSession({ createdBy: currentUser });
            // /api/observation/ai/... 未命中拦截器解包规则,拿到的是原始响应体
            sid = res?.data?.sessionId ?? null;
            if (sid) {
              sessionIdRef.current = sid;
              setCurrentSessionId(sid);
            }
          } catch (err) {
            console.warn('[CustomAi] create session failed', err);
            antdMessage.error('创建会话失败');
            throw err;
          }
        }
        // 新会话(无论是主动 create 还是这里兜底 create)的首次提问:
        // 用用户内容(截断)作为会话名,后台异步更新,不阻塞正文发送
        if (sid && !hasAskedRef.current) {
          hasAskedRef.current = true;
          const title = buildSessionTitle(content);
          updateAiSession({ sessionId: sid, title, updateBy: currentUser })
            .then(() => {
              // 更新成功后刷新一次列表,让下拉中的新会话显示为最新标题
              fetchSessions();
            })
            .catch((err) => {
              console.warn('[CustomAi] update session title failed', err);
            });
        }
        const requestBody: Record<string, any> = {
          sessionId: sid,
          sender: currentUser,
          content,
        };
        // 从链接触发场景:首次发起 ask 时带上 msgType + ext.incidentId,用完即消耗
        if (pendingMsgTypeRef.current) {
          requestBody.msgType = pendingMsgTypeRef.current;
          pendingMsgTypeRef.current = null;
        }
        if (pendingIncidentIdRef.current) {
          requestBody.ext = {
            ...(requestBody.ext || {}),
            incidentId: pendingIncidentIdRef.current,
          };
          pendingIncidentIdRef.current = null;
        }
        return {
          headers: {
            'Content-Type': 'application/json',
          },
          body: JSON.stringify(requestBody),
        };
      },
      /**
       * AGUI 协议下,第三个参数 parsedResult 已是适配器解析好的 AIMessageContent(数组)
       * 直接返回即可让 ChatList 渲染出思考过程 + Markdown 正文
       * 如需业务定制(比如过滤某些 activity),可在此加工后再返回
       */
      // onMessage: (_chunk, _message, parsedResult) => {
      //   return parsedResult ?? null;
      // },
    },
  });

  /** 拉取历史会话列表 */
  const fetchSessions = useCallback(async () => {
    if (!currentUser) return;
    setHistoryLoading(true);
    try {
      const res = await getAiSessionPage({ cursor: 0, size: 50 });
      // 拦截器已解包,res 就是 { list, nextCursor, hasMore }
      const list = (res as any)?.list ?? (res as any)?.data?.list ?? [];
      setSessions(Array.isArray(list) ? list : []);
    } catch (e) {
      // 后端接口未提供时静默失败,展示空列表
      console.warn('[CustomAi] fetch sessions failed', e);
      setSessions([]);
    } finally {
      setHistoryLoading(false);
    }
  }, [currentUser]);

  /** 抽屉打开时拉一次会话列表(仅"关→开"触发,关闭时不拉) */
  useEffect(() => {
    if (visible) {
      fetchSessions();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [visible]);

  /** 打开历史会话下拉时按需刷新一次列表(仅"关→开"触发,关闭下拉时不再重复拉) */
  useEffect(() => {
    if (historyOpen) {
      fetchSessions();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [historyOpen]);

  /** ref 中保存最新的 handlePickHistory,供自动选中第一条会话的 effect 使用 */
  const handlePickHistoryRef = useRef<(item: IAiSession) => void>(() => {});

  /**
   * 首次拉到历史会话列表后,自动选中第一条并加载其消息
   * 只在整个组件生命周期内触发一次,避免用户"新建会话"后又被覆盖
   */
  useEffect(() => {
    if (hasAutoPickedRef.current) return;
    if (!visible) return;
    if (historyLoading) return;
    if (!sessions || sessions.length === 0) return;
    if (currentSessionId) return;
    // 有 pending 的 incidentId / msgType,说明正在处理外部事件流(customai:sendPrompt),
    // 会话选择应由事件流决定,禁止此处抢跑触发 record/page
    if (pendingIncidentIdRef.current || pendingMsgTypeRef.current) return;
    hasAutoPickedRef.current = true;
    handlePickHistoryRef.current?.(sessions[0]);
  }, [visible, historyLoading, sessions, currentSessionId]);

  /**
   * 触发一次"用户提问 + AI 流式回复"
   * - 调 chatEngine.sendUserMessage 让引擎自动创建 user/assistant 两条消息
   * - 同时把用户消息持久化到后端
   */
  const handleSendPrompt = useCallback(
    (prompt: string) => {
      const text = (prompt ?? '').trim();
      if (!text || !chatEngine) return;
      chatEngine.sendUserMessage?.({ prompt: text });
    },
    [chatEngine, currentUser],
  );

  // 用户在输入框中发送消息
  const handleSend = async (e: CustomEvent<TdChatSenderParams>) => {
    const { value } = e.detail;
    const text = (value ?? '').trim();
    if (!text) return;
    await chatEngine.sendUserMessage({ prompt: text });
    setInputValue('');
  };

  // 停止生成
  const handleStop = () => {
    chatEngine.abortChat();
  };

  /**
   * 清空当前对话上下文(纯本地重置,不发请求):
   * - 停止流式回复
   * - 清空消息列表,并重新灌入欢迎消息(否则界面会全空)
   * - 重置 sessionId / seqNo
   */
  const handleClear = useCallback(() => {
    handleStop();
    chatEngine?.clearMessages?.();
    // clearMessages 只会把 messages 清空为 [],不会自动恢复到 defaultMessages
    // 这里主动把欢迎消息灌回去,保证"新建会话"后仍展示引导内容
    (chatEngine as any)?.setMessages?.(DEFAULT_MESSAGES, 'replace');
    setCurrentSessionId(null);
    sessionIdRef.current = null;
    hasAskedRef.current = false;
    seqNoRef.current = 0;
    // 反馈状态是按当前会话记忆的,新建/清空会话时需要一并清掉
    setFeedbackMap({});
  }, [chatEngine, handleStop]);

  /**
   * 新建会话(业务操作):
   * 1. 先调 handleClear 做界面重置
   * 2. 调 createAiSession 拿到新 sessionId,写入 state / ref
   * 3. 刷新历史列表,让新会话出现在下拉里
   * 若创建失败给出提示,下一次发消息时 onRequest 会兜底创建
   */
  const handleCreateSession = useCallback(async () => {
    handleClear();
    try {
      const res: any = await createAiSession({ createdBy: currentUser });
      const sid: number | null = res?.data?.sessionId ?? res?.sessionId ?? null;
      if (sid) {
        sessionIdRef.current = sid;
        setCurrentSessionId(sid);
        hasAskedRef.current = false;
        fetchSessions();
      }
    } catch (err) {
      console.warn('[CustomAi] create session failed', err);
      antdMessage.error('创建会话失败');
    }
  }, [handleClear, currentUser, fetchSessions]);

  /** 关闭抽屉 */
  const handleClose = useCallback(() => {
    handleStop();
    setVisible(false);
  }, [handleStop]);

  /**
   * 监听 AI 流式回复完成,把最终 AI 内容落库
   * 只在 status 从 streaming/pending 变为 complete/idle 时触发一次
   */
  const prevStatusRef = useRef<string | undefined>(undefined);
  useEffect(() => {
    const prev = prevStatusRef.current;
    prevStatusRef.current = status as string;
    // 由生成中转为空闲时,认为最新 AI 回复已完成
    const finished = (prev === 'streaming' || prev === 'pending') && status !== 'streaming' && status !== 'pending';
    if (!finished) return;
    if (!currentSessionId) return;
    // 取最后一条 assistant 消息
    const last = [...(messages || [])].reverse().find((m: any) => m?.role === 'assistant');
    if (!last) return;
    // 拼接文本内容
    const text = (last.content || [])
      .map((c: any) => {
        if (typeof c?.data === 'string') return c.data;
        return '';
      })
      .join('');
    if (!text) return;
  }, [status]);

  /** 点击历史会话某一项:加载该会话的消息列表 */
  const handlePickHistory = useCallback(
    async (item: IAiSession) => {
      setHistoryOpen(false);
      const sid = item.sessionId ?? item.id;
      try {
        handleStop();
        chatEngine?.clearMessages?.();
        const res = await getAiMessagePage({ sessionId: sid, cursor: 0, size: 200 });
        const list: IAiMessage[] = (res as any)?.list ?? (res as any)?.data?.list ?? [];
        // 转成 chat 组件消息结构,通过 setMessages(replace) 灌入
        const chatMessages: ChatMessagesData[] = (list || [])
          .sort((a, b) => a.seqNo - b.seqNo)
          .map(
            (m) =>
              ({
                id: String(m.messageId ?? m.id),
                role: m.senderType === 'USER' ? 'user' : 'assistant',
                content: [
                  {
                    type: 'text',
                    status: 'complete',
                    data: m.content || '',
                  },
                ],
              } as any),
          );
        (chatEngine as any)?.setMessages?.(chatMessages, 'replace');
        // 更新会话上下文
        setCurrentSessionId(sid);
        sessionIdRef.current = sid;
        // 历史会话已经有内容,不再自动改标题
        hasAskedRef.current = true;
        seqNoRef.current = list?.length ? Math.max(...list.map((m) => m.seqNo || 0)) : 0;
        // 切换到别的会话,当前会话的本地反馈状态失效,清空
        setFeedbackMap({});
      } catch (e) {
        console.warn('[CustomAi] load session messages failed', e);
        antdMessage.error('加载历史会话失败');
      }
    },
    [chatEngine, handleStop],
  );

  // 同步最新的 handlePickHistory 到 ref,供"自动选中第一条会话"effect 调用
  useEffect(() => {
    handlePickHistoryRef.current = handlePickHistory;
  }, [handlePickHistory]);

  /** 删除某个历史会话(逻辑删除该会话下所有消息,不再二次确认) */
  const handleDeleteSession = useCallback(
    async (item: IAiSession, e?: React.MouseEvent) => {
      e?.stopPropagation();
      const sid = item.sessionId;
      try {
        await deleteAiSession({ sessionId: sid });
        antdMessage.success('已删除该会话');
        // 如果删除的是当前会话,则自动切到"下一条"(没有下一条则回退到上一条;都没有则重置)
        if (currentSessionId === sid) {
          const idx = sessions.findIndex((s) => (s.sessionId ?? s.id) === sid);
          const next = idx >= 0 ? sessions[idx + 1] ?? sessions[idx - 1] : undefined;
          if (next) {
            handlePickHistoryRef.current?.(next);
          } else {
            handleClear();
          }
        }
        fetchSessions();
      } catch (err) {
        console.warn('[CustomAi] delete session failed', err);
        antdMessage.error('删除失败');
      }
    },
    [currentSessionId, sessions, fetchSessions, handleClear],
  );

  /** 进入重命名态 */
  const handleStartRename = useCallback((item: IAiSession, e: React.MouseEvent) => {
    e.stopPropagation();
    setEditingId(item.sessionId ?? item.id);
    setEditingTitle(item.title || '');
  }, []);

  /** 取消重命名 */
  const handleCancelRename = useCallback((e?: React.MouseEvent) => {
    e?.stopPropagation();
    setEditingId(null);
    setEditingTitle('');
  }, []);

  /** 确认重命名 */
  const handleConfirmRename = useCallback(
    async (item: IAiSession, e?: React.MouseEvent) => {
      e?.stopPropagation();
      const sid = item.sessionId ?? item.id;
      const title = (editingTitle || '').trim();
      if (!title) {
        antdMessage.warning('会话名不能为空');
        return;
      }
      if (title === item.title) {
        handleCancelRename();
        return;
      }
      try {
        await updateAiSession({ sessionId: sid, title });
        antdMessage.success('已更新会话名');
        setEditingId(null);
        setEditingTitle('');
        fetchSessions();
      } catch (err) {
        console.warn('[CustomAi] rename session failed', err);
        antdMessage.error('重命名失败');
      }
    },
    [editingTitle, currentUser, fetchSessions, handleCancelRename],
  );

  /** 历史会话下拉面板内容(平铺列表,不做分组) */
  const renderHistoryPanel = useCallback(() => {
    return (
      <div className={styles.historyPanel}>
        <div className={styles.historyHeader}>
          <span className={styles.historyTitle}>历史会话</span>
          <span className={styles.historyCount}>共 {sessions.length} 条</span>
        </div>
        <div className={styles.historyList}>
          {historyLoading ? (
            <div style={{ textAlign: 'center', padding: '24px 0' }}>
              <Spin size='small' />
            </div>
          ) : sessions.length === 0 ? (
            <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description='暂无历史会话' style={{ padding: '16px 0' }} />
          ) : (
            sessions.map((it) => {
              const sid = it.sessionId ?? it.id;
              const isEditing = editingId === sid;
              const isActive = currentSessionId === sid;
              return (
                <div
                  key={it.id}
                  className={`${styles.historyItem} ${isActive ? styles.historyItemActive : ''} ${isEditing ? styles.historyItemEditing : ''}`}
                  onClick={() => {
                    if (isEditing) return;
                    handlePickHistory(it);
                  }}
                >
                  {isEditing ? (
                    <>
                      <Input
                        size='small'
                        autoFocus
                        value={editingTitle}
                        className={styles.historyItemInput}
                        onChange={(e) => setEditingTitle(e.target.value)}
                        onClick={(e) => e.stopPropagation()}
                        onPressEnter={(e) => handleConfirmRename(it, e as any)}
                        onKeyDown={(e) => {
                          if (e.key === 'Escape') handleCancelRename(e as any);
                        }}
                      />
                      <span className={styles.historyItemActions} onClick={(e) => e.stopPropagation()}>
                        <Button
                          type='text'
                          size='small'
                          className={styles.historyItemIconBtn}
                          icon={<CheckOutlined />}
                          onClick={(e) => handleConfirmRename(it, e)}
                        />
                        <Button
                          type='text'
                          size='small'
                          className={styles.historyItemIconBtn}
                          icon={<CloseOutlined />}
                          onClick={(e) => handleCancelRename(e)}
                          style={{ marginRight: '6px' }}
                        />
                      </span>
                    </>
                  ) : (
                    <>
                      <span className={styles.historyItemTitle}>{it.title || '未命名会话'}</span>
                      <span className={styles.historyItemTime}>{formatSessionTime(it.createdAt)}</span>
                      <span className={styles.historyItemActions} onClick={(e) => e.stopPropagation()}>
                        <Tooltip title='重命名' zIndex={1300}>
                          <Button
                            type='text'
                            size='small'
                            className={styles.historyItemIconBtn}
                            icon={<EditOutlined />}
                            onClick={(e) => handleStartRename(it, e)}
                          />
                        </Tooltip>
                        <Tooltip title='删除' zIndex={1300}>
                          <Button
                            type='text'
                            size='small'
                            className={`${styles.historyItemIconBtn} ${styles.historyItemDelete}`}
                            icon={<DeleteOutlined />}
                            onClick={(e) => handleDeleteSession(it, e)}
                          />
                        </Tooltip>
                      </span>
                    </>
                  )}
                </div>
              );
            })
          )}
        </div>
      </div>
    );
  }, [
    sessions,
    historyLoading,
    handlePickHistory,
    handleDeleteSession,
    editingId,
    editingTitle,
    currentSessionId,
    handleStartRename,
    handleConfirmRename,
    handleCancelRename,
  ]);

  /** 拖拽 Drawer 左边缘以调整宽度 */
  const handleResizeMouseDown = useCallback(
    (e: React.MouseEvent) => {
      e.preventDefault();
      isDraggingRef.current = true;
      startXRef.current = e.clientX;
      startWidthRef.current = drawerWidth;
      document.body.style.cursor = 'col-resize';
      document.body.style.userSelect = 'none';

      const handleMouseMove = (ev: MouseEvent) => {
        if (!isDraggingRef.current) return;
        const delta = startXRef.current - ev.clientX;
        const newWidth = Math.min(MAX_WIDTH, Math.max(MIN_WIDTH, startWidthRef.current + delta));
        setDrawerWidth(newWidth);
      };

      const handleMouseUp = () => {
        isDraggingRef.current = false;
        document.body.style.cursor = '';
        document.body.style.userSelect = '';
        document.removeEventListener('mousemove', handleMouseMove);
        document.removeEventListener('mouseup', handleMouseUp);
      };

      document.addEventListener('mousemove', handleMouseMove);
      document.addEventListener('mouseup', handleMouseUp);
    },
    [drawerWidth],
  );

  /**
   * 监听外部触发事件,复用与 ChatAi 完全一致的 prompt payload 结构
   * 事件名:customai:sendPrompt
   * payload:{ prompt: string; incidentId?: string }
   */
  useEffect(() => {
    const onExternalSend = async (e: Event) => {
      const detail = (e as CustomEvent<ISendPromptEventDetail>).detail;
      if (!detail) return;
      const { prompt, sessionId: linkSessionId, fromLink, incidentId } = detail;

      setVisible(true);
      // 外部事件流会自己决定要加载哪个会话(URL sessionId / submit 返回的 sessionId 等),
      // 这里立即占位屏蔽"自动选中第一条会话"的 effect,避免 setVisible→fetchSessions 期间
      // 该 effect 抢先执行 handlePickHistory,导致 record/page 被重复调用
      hasAutoPickedRef.current = true;
      // 有 incidentId 时,提前写入 pendingIncidentIdRef 作为"外部事件流正在处理中"的标记,
      // 供自动选中 effect 的守卫使用(即便 hasAutoPickedRef 意外为 false 也能兜底屏蔽)
      if (incidentId) {
        pendingIncidentIdRef.current = incidentId;
      }

      /** 抽取:根据 sessionId 加载历史消息并注入 chat,同时同步 ref/state */
      const loadSessionMessages = async (sid: number) => {
        sessionIdRef.current = sid;
        setCurrentSessionId(sid);
        hasAskedRef.current = true;
        hasAutoPickedRef.current = true;
        // 加载新会话前先清掉旧会话的本地反馈状态
        setFeedbackMap({});
        try {
          handleStop();
          chatEngine?.clearMessages?.();
          const res = await getAiMessagePage({ sessionId: sid, cursor: 0, size: 200 });
          const list: IAiMessage[] = (res as any)?.list ?? (res as any)?.data?.list ?? [];
          const chatMessages: ChatMessagesData[] = (list || [])
            .sort((a, b) => a.seqNo - b.seqNo)
            .map(
              (m) =>
                ({
                  id: String(m.messageId ?? m.id),
                  role: m.senderType === 'USER' ? 'user' : 'assistant',
                  content: [
                    {
                      type: 'text',
                      status: 'complete',
                      data: m.content || '',
                    },
                  ],
                } as any),
            );
          (chatEngine as any)?.setMessages?.(chatMessages, 'replace');
          seqNoRef.current = list?.length ? Math.max(...list.map((m) => m.seqNo || 0)) : 0;
        } catch (err) {
          console.warn('[CustomAi] load session messages failed', err);
        }
      };

      // 1. 链接上带了 sessionId:把它设为当前会话并拉取历史消息(避免后续被首次提问覆写会话名)
      if (linkSessionId != null && linkSessionId !== '') {
        const sid = Number(linkSessionId);
        if (!Number.isNaN(sid)) {
          await loadSessionMessages(sid);
        }
      }

      // 2. 只要带了 incidentId(不论是否 fromLink),都先拉一次故障分析状态,拿 actionType 决定后续动作
      //    - ATTACH_STREAM:需要把 actionType 作为 msgType 传给首次 ask(对接实时流)
      //    - VIEW_RESULT :直接查看历史结论,不发 ask;非链接触发时需先 submit 拿 sessionId 再加载消息
      //    - NORMAL_CHAT :走常规对话,不需要带 msgType
      let actionType: string | undefined;
      if (incidentId) {
        try {
          const statusRes: any = await getIncidentAnalysisStatus({ incidentId });
          actionType = statusRes?.actionType ?? statusRes?.data?.actionType;
          if (actionType === 'ATTACH_STREAM') {
            pendingMsgTypeRef.current = actionType;
          }
          pendingIncidentIdRef.current = incidentId;
        } catch (err) {
          console.warn('[CustomAi] get incident analysis status failed', err);
          // 即便 status 接口失败,也把 incidentId 带上,便于后端追溯
          pendingIncidentIdRef.current = incidentId;
        }
      }

      // 3. VIEW_RESULT:直接查看历史结论,不再触发 ask
      //    - 链接触发:第 1 步已按 URL 上的 sessionId 加载好消息
      //    - 非链接触发:URL 上没有 sessionId,需先 submit 拿到 sessionId,再据此加载消息
      if (actionType === 'VIEW_RESULT') {
        if (!fromLink && incidentId) {
          try {
            const submitRes: any = await submitIncidentAnalysis({ incidentId });
            const sid: number | undefined = submitRes?.sessionId ?? submitRes?.data?.sessionId;
            if (sid) {
              await loadSessionMessages(sid);
              // 消耗掉 pendingIncidentIdRef,避免用户在此会话继续提问时把 incidentId 挂在 ext 上
              pendingIncidentIdRef.current = null;
            } else {
              antdMessage.error('未获取到诊断报告会话');
            }
          } catch (err) {
            console.warn('[CustomAi] submit incident analysis failed', err);
            antdMessage.error('加载诊断报告失败');
          }
        }
        return;
      }

      // 3.1 NORMAL_CHAT:走常规对话,必须开一个新会话(即使 URL 上带了 sessionId 也要忽略)
      //     直接调 handleClear 重置会话上下文,onRequest 首次发送时会走 createAiSession 分支
      if (actionType === 'NORMAL_CHAT') {
        handleClear();
      }

      // 4. 等抽屉渲染,ChatBot 实例就绪后发送
      window.setTimeout(() => {
        if (prompt) handleSendPrompt(prompt);
      }, 200);
    };

    window.addEventListener('customai:sendPrompt', onExternalSend as EventListener);
    return () => {
      window.removeEventListener('customai:sendPrompt', onExternalSend as EventListener);
    };
  }, [handleSendPrompt, chatEngine, handleStop, handleClear]);

  /** 点击 header 按钮直接打开抽屉(进入空对话,等待用户输入) */
  const handleOpen = useCallback(() => {
    setVisible(true);
  }, []);

  return (
    <>
      <span className={styles.chatAiBtn} onClick={handleOpen}>
        <img src={p1} alt='' style={{ width: '20px', marginRight: '8px' }} />
        可观测智能体
      </span>
      <Drawer
        open={visible}
        onClose={handleClose}
        placement='right'
        width={drawerWidth}
        headerStyle={{ display: 'none' }}
        bodyStyle={{ position: 'relative' }}
        className={styles.customAiDrawer}
        zIndex={1100}
      >
        <div className={styles.resizeHandle} onMouseDown={handleResizeMouseDown} />
        <div className={styles.header}>
          <div className={styles.title}>可观测平台智能体</div>
          <div className={styles.actions}>
            <Tooltip title='新建会话' zIndex={1200}>
              <Button type='text' className={styles.headerBtn} icon={<PlusOutlined />} onClick={handleCreateSession} />
            </Tooltip>
            <Tooltip title='历史会话' zIndex={1200}>
              <Dropdown
                open={historyOpen}
                onOpenChange={setHistoryOpen}
                trigger={['click']}
                dropdownRender={renderHistoryPanel}
                getPopupContainer={(trigger) => (trigger.parentElement as HTMLElement) || document.body}
              >
                <Button type='text' className={styles.headerBtn} icon={<HistoryOutlined />} />
              </Dropdown>
            </Tooltip>
            <Tooltip title='关闭' zIndex={1200}>
              <Button type='text' className={styles.headerBtn} icon={<CloseOutlined />} onClick={handleClose} />
            </Tooltip>
          </div>
        </div>
        <div className={styles.chatBody}>
          {/* 消息列表 */}
          <ChatList>
            {(() => {
              // ---- 首次反馈引导:整个应用生命周期只脉冲一次 ----
              // 用 localStorage 记忆,一旦引导过就永久关闭;这里在 render 期间快速判定,
              // 由内部 MessageFeedback 挂载 effect 时写回(避免 render 有副作用)
              const GUIDE_KEY = 'customai:feedbackGuideDone';
              let guideDone = false;
              try {
                guideDone = window.localStorage.getItem(GUIDE_KEY) === '1';
              } catch (_) {
                // 隐私模式/存储不可用:退化为"每次会话都可能引导一次"也无所谓
                guideDone = false;
              }
              // 需要预扫一遍,找到"第一条会展示反馈按钮的 AI 消息 id",只对它做脉冲
              const list = messages.length === 0 ? DEFAULT_MESSAGES : messages;
              let firstFeedbackMid = '';
              if (!guideDone) {
                for (const m of list as any[]) {
                  const rid = String(m?.id ?? '');
                  const isA = m?.role === 'assistant';
                  const bmid = resolveBackendMessageId(m);
                  const savedEvt = Array.isArray(m?.content)
                    ? m.content.some((c: any) => c?.type === 'custom' && c?.data?.name === 'MESSAGE_SAVED')
                    : false;
                  const streaming = status === 'pending' || status === 'streaming';
                  const history = !streaming && rid && rid !== 'welcome';
                  const canFb = isA && rid !== 'welcome' && !!bmid && !!currentSessionId && (savedEvt || history);
                  if (canFb) {
                    firstFeedbackMid = bmid;
                    break;
                  }
                }
              }

              return list.map((message) => {
                // rawId:引擎侧的消息 id
                // - 历史会话:就是后端 messageId(handlePickHistory 里显式塞入)
                // - 正在 ask:是 chat-engine 生成的临时 uuid,只能做 React key、欢迎语过滤
                const rawId = String((message as any)?.id ?? '');
                // backendMid:后端真实的 messageId
                // - 历史消息 → 等于 rawId
                // - 流式消息 → 从 AGUI CUSTOM(MESSAGE_SAVED) 里解析,收到之前拿到的其实是临时 id
                const backendMid = resolveBackendMessageId(message);
                const isAssistant = (message as any)?.role === 'assistant';
                const isStreaming = status === 'pending' || status === 'streaming';
                // 只有真正拿到"后端 messageId"(即 backendMid 不等于流式期间的临时 id)时才允许反馈
                // 判断标准:content 中含 MESSAGE_SAVED,或该消息本身就是历史消息(rawId 不是 welcome 且 backendMid=rawId)
                const hasSavedEvent = Array.isArray((message as any)?.content)
                  ? (message as any).content.some((c: any) => c?.type === 'custom' && c?.data?.name === 'MESSAGE_SAVED')
                  : false;
                const isHistory = !isStreaming && rawId && rawId !== 'welcome';
                const showFeedback = isAssistant && rawId !== 'welcome' && !!backendMid && !!currentSessionId && (hasSavedEvent || isHistory);
                // 复制按钮的可见条件比反馈更宽松:只要是 assistant 消息且非欢迎语即可
                // 流式中也允许复制已生成的部分;不依赖 backendMid / currentSessionId
                const showCopy = isAssistant && rawId !== 'welcome';
                // 把 content 中所有 text / markdown 类型的 data 拼成纯文本,用于复制
                // 其它 type(reasoning / activity / custom / suggestion 等)不参与复制正文
                const plainText = Array.isArray((message as any)?.content)
                  ? (message as any).content
                      .filter((c: any) => c && (c.type === 'text' || c.type === 'markdown') && typeof c.data === 'string')
                      .map((c: any) => c.data as string)
                      .join('')
                  : '';
                // 只要 showCopy 或 showFeedback 有一个为真,就渲染 MessageFeedback 组件(内部按需展示按钮)
                const showActionbar = showCopy || showFeedback;
                // 是否给当前这条消息做首次引导脉冲:仅在"未引导过 + 是第一条可反馈的消息"时触发
                const isGuideTarget = !guideDone && showFeedback && backendMid === firstFeedbackMid;
                return (
                  <ChatMessage
                    key={rawId}
                    message={message}
                    placement={(message as any).role === 'user' ? 'right' : 'left'}
                    variant={(message as any).role === 'user' ? 'base' : 'text'}
                    handleActions={{
                      // 欢迎语中的 suggestion 点击 → 作为用户提问发送
                      suggestion: (data: any) => {
                        const prompt: string = data?.content?.prompt || data?.content?.title || '';
                        if (prompt) handleSendPrompt(prompt);
                      },
                    }}
                  >
                    {/*
                    slot="actionbar" 会被 t-chat-item 内部的 <slot name="actionbar"> 接收,
                    渲染到消息底部的操作栏位置;此处放我们自绘的复制 / 点赞 / 点踩组件
                    注意:传给 MessageFeedback 的是后端真实 messageId(backendMid),而非 rawId
                    - showCopy:是否展示复制按钮(条件宽松)
                    - showFeedback:是否展示点赞/点踩按钮(需要后端真实 messageId)
                    - highlightGuide:仅第一条可反馈消息 + 未引导过时开启,由内部脉冲 4.5s 自动关闭
                  */}
                    {showActionbar && (
                      <MessageFeedback
                        messageId={backendMid}
                        sessionId={currentSessionId as number}
                        feedbackUser={currentUser}
                        currentType={feedbackMap[backendMid]}
                        onFeedback={handleFeedbackDone}
                        plainText={plainText}
                        showCopy={showCopy}
                        showFeedback={showFeedback}
                        highlightGuide={isGuideTarget}
                        onGuideShown={() => {
                          try {
                            window.localStorage.setItem(GUIDE_KEY, '1');
                          } catch (_) {
                            /* 忽略存储失败 */
                          }
                        }}
                      />
                    )}
                  </ChatMessage>
                );
              });
            })()}
          </ChatList>

          {/* 输入框 */}
          <ChatSender
            value={inputValue}
            placeholder='请输入内容'
            loading={status === 'pending' || status === 'streaming'}
            onChange={(e) => setInputValue(e.detail)}
            onSend={handleSend}
            onStop={handleStop}
          />
        </div>
      </Drawer>
    </>
  );
};

export default CustomAi;
