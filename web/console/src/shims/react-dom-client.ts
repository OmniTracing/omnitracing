/**
 * react-dom/client 兼容 shim
 *
 * 背景:
 * - 项目使用 React 17,react-dom 包没有 'react-dom/client' 子入口
 * - 但部分第三方库(如 @tdesign-react/chat)硬编码了 `import 'react-dom/client'`
 *   这会导致 Vite/esbuild 解析失败:`Could not resolve "react-dom/client"`
 *
 * 解决方案:
 * - 用本文件作为 alias 目标,提供 createRoot / hydrateRoot 的最小兼容实现
 * - 这两个 API 把 React 18 的并发渲染 API 映射回 React 17 的 ReactDOM.render
 * - 对仅做 import 副作用而不真正调用这些 API 的库来说,直接 import 即可成功
 */
import * as ReactDOM from 'react-dom';

export function createRoot(container: Element | DocumentFragment) {
  return {
    render(children: any) {
      // @ts-ignore React 17 的 render API
      ReactDOM.render(children, container);
    },
    unmount() {
      // @ts-ignore React 17 的卸载 API
      ReactDOM.unmountComponentAtNode(container);
    },
  };
}

export function hydrateRoot(container: Element | Document, children: any) {
  // @ts-ignore React 17 的 hydrate API
  ReactDOM.hydrate(children, container);
  return {
    render(next: any) {
      // @ts-ignore
      ReactDOM.render(next, container);
    },
    unmount() {
      // @ts-ignore
      ReactDOM.unmountComponentAtNode(container);
    },
  };
}

export default { createRoot, hydrateRoot };
