export type AguiSseEvent = Record<string, any>;

function parseSseFrame(frame: string): AguiSseEvent | null {
  const lines = frame.split(/\r?\n/);
  const dataLines: string[] = [];
  for (const line of lines) {
    if (line.startsWith('data:')) {
      dataLines.push(line.slice('data:'.length).trimStart());
    }
  }
  const data = dataLines.join('\n').trim();
  if (!data) {
    return null;
  }
  try {
    return JSON.parse(data) as AguiSseEvent;
  } catch {
    return { type: 'RAW', raw: data };
  }
}

export async function streamAguiSse(
  url: string,
  payload: unknown,
  options: {
    headers?: Record<string, string>;
    signal?: AbortSignal;
    onEvent: (evt: AguiSseEvent) => void;
  },
): Promise<void> {
  // 提取 forwardedProps 并将其转换为 headers
  let finalPayload = payload;
  let finalHeaders: Record<string, string> = {
    'content-type': 'application/json',
    accept: 'text/event-stream',
    ...(options.headers ?? {}),
  };

  // 如果 payload 是对象且包含 forwardedProps，则提取并转换为 headers
  if (payload && typeof payload === 'object' && !Array.isArray(payload)) {
    const payloadObj = payload as Record<string, any>;

    // 提取 forwardedProps 中的 domainId 作为 chat-bi-domainId header
    if (payloadObj.forwardedProps && typeof payloadObj.forwardedProps === 'object') {
      // 从 payload 中移除 forwardedProps，避免重复发送
      const { forwardedProps: _, ...restPayload } = payloadObj;
      finalPayload = restPayload;
    }

    // 确保 body 中包含 chatText 和 conversationId 参数
    if (finalPayload && typeof finalPayload === 'object' && !Array.isArray(finalPayload)) {
      const finalPayloadObj = finalPayload as Record<string, any>;

      // 如果 payload 中有 messages 数组，提取第一个消息的 content 作为 chatText
      if (Array.isArray(finalPayloadObj.messages) && finalPayloadObj.messages.length > 0) {
        const firstMessage = finalPayloadObj.messages[0];
        if (firstMessage && typeof firstMessage === 'object' && firstMessage.content) {
          finalPayloadObj.chatText = firstMessage.content;
        }
      }

      // 将 threadId 作为 conversationId
      if (finalPayloadObj.threadId) {
        finalPayloadObj.conversationId = finalPayloadObj.threadId;
      }
    }
  }

  const response = await fetch(url, {
    method: 'POST',
    headers: finalHeaders,
    body: JSON.stringify(finalPayload),
    signal: options.signal,
  });

  if (!response.ok) {
    const text = await response.text().catch(() => '');
    throw new Error(`AG-UI request failed (${response.status}): ${text || response.statusText}`);
  }

  if (!response.body) {
    throw new Error('AG-UI response body is empty.');
  }

  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = '';

  while (true) {
    const { value, done } = await reader.read();
    if (done) {
      break;
    }
    buffer += decoder.decode(value, { stream: true });
    buffer = buffer.replace(/\r\n/g, '\n');

    while (true) {
      const boundaryIndex = buffer.indexOf('\n\n');
      if (boundaryIndex === -1) {
        break;
      }
      const frame = buffer.slice(0, boundaryIndex);
      buffer = buffer.slice(boundaryIndex + 2);
      const event = parseSseFrame(frame);
      if (event) {
        options.onEvent(event);
      }
    }
  }

  const tail = buffer.trim();
  if (tail) {
    const event = parseSseFrame(tail);
    if (event) {
      options.onEvent(event);
    }
  }
}
