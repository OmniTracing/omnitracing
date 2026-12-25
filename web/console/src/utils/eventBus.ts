// 事件类型映射：键为事件名，值为事件参数类型（支持 void 表示无参数）
type EventMap = {
  // 无参数事件
  modalOpen: void;
  modalClose: void;
  refresh: void;
  // 有参数事件
  dataUpdated: { id: number; message: string };
  countChange: number;
  // 可扩展更多事件...
};

class EventBus<Events extends Record<string, any>> {
  private events: {
    [K in keyof Events]?: Array<(payload: Events[K]) => void>;
  } = {};

  /**
   * 订阅事件
   * @param eventName 事件名称
   * @param callback 回调函数（无参数事件的回调无需接收参数）
   * @returns 取消订阅的函数
   */
  on<K extends keyof Events>(eventName: K, callback: (payload: Events[K]) => void): () => void {
    if (!this.events[eventName]) {
      this.events[eventName] = [];
    }
    this.events[eventName]!.push(callback);

    return () => {
      this.off(eventName, callback);
    };
  }

  /**
   * 取消订阅事件
   */
  off<K extends keyof Events>(eventName: K, callback: (payload: Events[K]) => void): void {
    if (!this.events[eventName]) return;
    this.events[eventName] = this.events[eventName]!.filter((cb) => cb !== callback);
  }

  /**
   * 触发事件（支持无参数事件）
   * @param eventName 事件名称
   * @param payload 事件参数（无参数事件可省略）
   */
  emit<K extends keyof Events>(eventName: K, ...payload: Events[K] extends void ? [] : [Events[K]]): void {
    if (!this.events[eventName]) return;

    // 无参数事件的 payload 为 undefined
    const payloadValue = payload.length ? payload[0] : (undefined as Events[K]);
    [...this.events[eventName]!].forEach((callback) => {
      callback(payloadValue);
    });
  }

  /**
   * 订阅一次事件
   */
  once<K extends keyof Events>(eventName: K, callback: (payload: Events[K]) => void): void {
    const wrapper = (payload: Events[K]) => {
      callback(payload);
      this.off(eventName, wrapper);
    };
    this.on(eventName, wrapper);
  }
}

export const eventBus = new EventBus<EventMap>();
