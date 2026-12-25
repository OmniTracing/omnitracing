import React, { useState, useRef, useCallback, useEffect } from 'react';
import { useHistory } from 'react-router-dom';
import { Drawer, Tooltip } from 'antd';
import styles from './index.module.less';
import p1 from './p1.png';

declare global {
  interface Window {
    ChatSDK: {
      init: (config: any) => Promise<{ show: (container: Element | null) => void }>;
      ChatEventKey: {
        STREAMING_STOP: string;
        CLOSE: string;
        CONVERSATION_CREATED: string;
        [key: string]: string;
      };
    };
  }
}

const MIN_WIDTH = 360;
const MAX_WIDTH = 1200;
const DEFAULT_WIDTH = 480;

// localStorage key 用于存储 incidentId -> conversationId 的映射
const CONVERSATION_MAP_KEY = 'chatai:conversationMap';
// localStorage key 用于存储最近一次的 conversationId
const LAST_CONVERSATION_KEY = 'chatai:lastConversationId';

/**
 * 获取 incidentId 对应的 conversationId
 */
function getConversationId(incidentId: string): string | null {
  try {
    const map = JSON.parse(localStorage.getItem(CONVERSATION_MAP_KEY) || '{}');
    return map[incidentId] || null;
  } catch {
    return null;
  }
}

/**
 * 存储 incidentId 对应的 conversationId
 */
function setConversationId(incidentId: string, conversationId: string) {
  try {
    const map = JSON.parse(localStorage.getItem(CONVERSATION_MAP_KEY) || '{}');
    map[incidentId] = conversationId;
    localStorage.setItem(CONVERSATION_MAP_KEY, JSON.stringify(map));
  } catch {
    // ignore
  }
}

/**
 * 获取最近一次的 conversationId
 */
function getLastConversationId(): string | null {
  return localStorage.getItem(LAST_CONVERSATION_KEY) || null;
}

/**
 * 存储最近一次的 conversationId
 */
function setLastConversationId(conversationId: string) {
  localStorage.setItem(LAST_CONVERSATION_KEY, conversationId);
}

function resolveAiServiceConfig() {
  return {
    agentId: import.meta.env.VITE_AI_AGENT_ID || '',
    baseURL: import.meta.env.VITE_AI_BASE_URL || '/api/ai',
    model: import.meta.env.VITE_AI_MODEL || 'gpt-4o-mini',
  };
}

const ChatAi: React.FC = () => {
  const history = useHistory();
  const [visible, setVisible] = useState(false);
  const [drawerWidth, setDrawerWidth] = useState(DEFAULT_WIDTH);
  const chatContainerRef = useRef<HTMLDivElement>(null);
  const chatInstanceRef = useRef<any>(null);
  const initializedRef = useRef(false);
  const pendingPromptRef = useRef<string | null>(null);
  const currentIncidentIdRef = useRef<string | null>(null);
  const isDraggingRef = useRef(false);
  const startXRef = useRef(0);
  const startWidthRef = useRef(DEFAULT_WIDTH);

  // 监听外部触发的事件，打开ChatAi并发送prompt
  useEffect(() => {
    const handleSendPrompt = (e: CustomEvent<{ prompt: string; incidentId?: string }>) => {
      console.log('触发 chatai:sendPrompt 事件', e.detail);
      const { prompt, incidentId } = e.detail;
      currentIncidentIdRef.current = incidentId || null;

      // 检查该 incidentId 是否已有对话记录
      const existingConversationId = incidentId ? getConversationId(incidentId) : null;

      if (existingConversationId) {
        // 已有会话记录，不需要 sendUserPrompt，重新初始化时传入 conversationId
        pendingPromptRef.current = null;
      } else {
        // 没有会话记录，需要发送 prompt
        pendingPromptRef.current = prompt;
      }

      // 销毁当前实例，重新初始化
      if (chatInstanceRef.current) {
        try {
          chatInstanceRef.current.destroy?.();
        } catch (e) {
          // ignore
        }
        chatInstanceRef.current = null;
      }
      initializedRef.current = false;
      if (chatContainerRef.current) {
        chatContainerRef.current.innerHTML = '';
      }
      setVisible(true);
    };
    window.addEventListener('chatai:sendPrompt', handleSendPrompt as EventListener);
    return () => {
      window.removeEventListener('chatai:sendPrompt', handleSendPrompt as EventListener);
    };
  }, []);

  // 拖拽调整宽度
  const handleMouseDown = useCallback(
    (e: React.MouseEvent) => {
      e.preventDefault();
      isDraggingRef.current = true;
      startXRef.current = e.clientX;
      startWidthRef.current = drawerWidth;
      document.body.style.cursor = 'col-resize';
      document.body.style.userSelect = 'none';

      const handleMouseMove = (ev: MouseEvent) => {
        if (!isDraggingRef.current) return;
        // Drawer从右侧弹出，鼠标左移时宽度增大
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

  const initChatSDK = useCallback(async (container: HTMLDivElement | null) => {
    console.log('initChatSDK', initializedRef.current, window.ChatSDK);
    if (initializedRef.current || !window.ChatSDK) return;
    try {
      const { init, ChatEventKey } = window.ChatSDK;

      // 确定 initialConversation 的值
      let initialConversation: string | boolean = false;
      const incidentId = currentIncidentIdRef.current;
      if (incidentId) {
        // 从故障页进入，尝试获取该 incidentId 对应的会话 ID
        const savedConversationId = getConversationId(incidentId);
        if (savedConversationId) {
          initialConversation = savedConversationId;
        }
      } else {
        // 非故障页进入，尝试获取最近一次的会话 ID
        const lastConversationId = getLastConversationId();
        if (lastConversationId) {
          initialConversation = lastConversationId;
        }
      }

      const chat: any = await init({
        header: {
          logo: '',
          title: '可观测平台智能体',
        },
        empty: `👋 你好！我是可观测AI 助手，可以帮助您定位告警、分析数据，以及解决任何知识问答～\n`,
        streamingTimeout: 1800,
        initialConversation,
        service: resolveAiServiceConfig(),
        autoLogin: true,
        showModels: true,
      });

      // 监听会话创建事件，记录 conversationId
      chat.on(ChatEventKey.CONVERSATION_CREATED, ({ conversationId }: { conversationId: string }) => {
        console.log('CONVERSATION_CREATED', conversationId);
        if (currentIncidentIdRef.current) {
          // 有 incidentId，存储映射关系
          setConversationId(currentIncidentIdRef.current, conversationId);
        } else {
          // 没有 incidentId，存储为最近一次的 conversationId
          setLastConversationId(conversationId);
        }
      });

      chat.on(ChatEventKey.STREAMING_STOP, ({ message }) => {
        console.log('STREAMING_STOP', message.content);
        let fullText = '';
        let isFinished = false;

        try {
          // content 是多行 JSON 拼接的字符串
          const lines = message.content.split('\n').filter(Boolean);
          lines.forEach((line: string) => {
            const event = JSON.parse(line);
            // 拼接文本片段（用 delta 字段）
            if (event.type === 'TEXT_MESSAGE_CONTENT') {
              fullText += event.delta || '';
            }
            // RUN_FINISHED 才是真正结束
            if (event.type === 'RUN_FINISHED') {
              isFinished = true;
            }
          });
        } catch (e) {
          console.error('解析 content 失败', e);
          return;
        }

        if (!isFinished || !fullText) return;

        console.log('完整回复文本:', fullText);

        // 提取 JSON（兼容带代码块和不带代码块两种情况）
        try {
          const match = fullText.match(/```json\s*([\s\S]*?)```/) || fullText.match(/(\{[\s\S]*\})/);
          const jsonStr = match ? match[1].trim() : fullText.trim();
          const data = JSON.parse(jsonStr);

          if (data.action === 'query_log') {
            console.log('跳转到日志页', data);
            const url = `/apm?type=log&logQuery=${encodeURIComponent(data.keyword)}`;
            history.push(url);
          }
        } catch (e) {
          // 普通文本回答，非 JSON，忽略
        }

        // 尝试从 message 中获取 conversationId 并存储
        if (message.conversationId) {
          if (currentIncidentIdRef.current) {
            setConversationId(currentIncidentIdRef.current, message.conversationId);
          } else {
            setLastConversationId(message.conversationId);
          }
        }
      });
      chat.show(container);
      chatInstanceRef.current = chat;
      initializedRef.current = true;
      chat.on(ChatEventKey.CLOSE, () => {
        setVisible(false);
      });
    } catch (error) {
      console.error('ChatSDK 初始化失败:', error);
    }
  }, []);

  const handleOpen = () => {
    setVisible(true);
  };

  const handleClose = () => {
    setVisible(false);
  };

  const handleAfterOpenChange = async (open: boolean) => {
    console.log('afterOpenChange', open, chatContainerRef.current, initializedRef.current);
    if (open && chatContainerRef.current && !initializedRef.current) {
      await initChatSDK(chatContainerRef.current);
      // 初始化完成后，如果有待发送的prompt则发送
      if (pendingPromptRef.current && chatInstanceRef.current) {
        chatInstanceRef.current.sendUserPrompt(pendingPromptRef.current);
        pendingPromptRef.current = null;
      }
    }
  };

  return (
    <>
      <span className={styles.chatAiBtn} onClick={handleOpen}>
        <img src={p1} alt='' style={{ width: '20px', marginRight: '8px' }} />
        可观测智能体
      </span>
      <Drawer
        headerStyle={{ display: 'none' }}
        placement='right'
        width={drawerWidth}
        open={visible}
        onClose={handleClose}
        afterOpenChange={handleAfterOpenChange}
        destroyOnClose={false}
        className={styles.chatDrawer}
        zIndex={1100}
      >
        <div className={styles.resizeHandle} onMouseDown={handleMouseDown} />
        <div ref={chatContainerRef} className={styles.chatContainer} />
      </Drawer>
    </>
  );
};

export default ChatAi;
