#!/usr/bin/env node
/* eslint-disable */
/**
 * 修复 omi 全局 JSX 类型污染
 *
 * 背景:
 *   node_modules/omi/omi.d.ts 通过 `declare global { namespace JSX { interface ElementClass extends Omi.Component<any> } }`
 *   把全局 JSX.ElementClass 强制约束为必须继承 Omi 的 Component,
 *   会导致 React 类组件(<Route/>、<Suspense/>、<Spin/> 等)一律报
 *   "cannot be used as a JSX component"。
 *
 *   omi 是被 @tdesign-react/chat -> tdesign-web-components -> omi 间接引入的,
 *   我们并未直接使用 omi。TypeScript 的 interface merging 无法反向"删除"
 *   已声明成员,所以只能从源头阻止这份类型被加载。
 *
 * 做法:
 *   1) 把 omi 的类型入口文件 omi.d.ts 覆盖为一个空模块导出,
 *      让 declare global 失效。
 *   2) omi 的运行时代码保持不变(浏览器原生 Web Components,与 TS 类型无关)。
 *
 * 该脚本通过 package.json 的 postinstall 钩子自动执行,
 * 保证每次 yarn install 后都能保持修复。
 */

const fs = require('fs');
const path = require('path');

const target = path.resolve(__dirname, '../node_modules/omi/omi.d.ts');

if (!fs.existsSync(target)) {
  // 依赖未安装或 omi 版本变更,静默跳过,避免阻断 CI
  console.log('[patch-omi] omi.d.ts not found, skip.');
  process.exit(0);
}

const stripped = `// This file is intentionally emptied by scripts/patch-omi.js
// to prevent omi from polluting the global JSX namespace.
// See scripts/patch-omi.js for details.
export {};
`;

const current = fs.readFileSync(target, 'utf8');
if (current === stripped) {
  console.log('[patch-omi] omi.d.ts already patched, skip.');
  process.exit(0);
}

fs.writeFileSync(target, stripped, 'utf8');
console.log('[patch-omi] omi.d.ts patched.');
