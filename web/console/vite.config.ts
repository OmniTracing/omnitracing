/*
 * Copyright 2022 Nightingale Team
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */
import { defineConfig, loadEnv, PluginOption } from 'vite';
import { md } from './plugins/md';
import plusResolve from './plugins/plusResolve';
import react from '@vitejs/plugin-react';
import path from 'path';
import { codeInspectorPlugin } from 'code-inspector-plugin';
import fs from 'fs';
const reactSvgPlugin = require('./plugins/svg');

const chunk2 = [
  '@codemirror/autocomplete',
  '@codemirror/highlight',
  '@codemirror/lint',
  '@codemirror/language',
  '@codemirror/state',
  '@codemirror/view',
  'codemirror-promql',
  '@codemirror/basic-setup',
];
const chunk3 = ['react-ace'];
const chunk1 = [
  'react',
  'react-router-dom',
  'react-dom',
  'moment',
  '@ant-design/icons',
  'umi-request',
  'lodash',
  'react-grid-layout',
  'd3',
  'ahooks',
  'color',
];
const antdChunk = ['antd'];

// https://vitejs.dev/config/
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  // 后端接口地址
  // 也可以通过环境变量来设置，创建 `.env` 文件，内容为 `PROXY=http://localhost:8080`
  let proxyURL = env.PROXY || 'http://localhost:8899';
  let plugins: PluginOption[] = [react(), md(), plusResolve(), reactSvgPlugin({ defaultExport: 'component', expandProps: 'end' })];

  if (env.VITE_IS_PRO) {
    proxyURL = env.PROXY_PRO;
  } else if (env.VITE_IS_ENT) {
    proxyURL = env.PROXY_ENT;
  }

  // 打印环境变量，方便调试
  console.log('当前环境:', env.VITE_APP_ENV);

  if (env.VITE_APP_ENV === 'development') {
    plugins.unshift(codeInspectorPlugin({ bundler: 'vite' }));
  }

  const apiProxyTarget = env.VITE_API_PROXY || 'http://127.0.0.1:17000';
  const dataApiProxyTarget = env.VITE_DATA_API_PROXY || 'http://127.0.0.1:8080';

  return {
    plugins,
    define: {
      __APP_ENV__: JSON.stringify(env.VITE_APP_ENV),
    },
    resolve: {
      alias: [
        {
          find: /^~/,
          replacement: '',
        },
        {
          find: '@',
          replacement: path.resolve(__dirname, './src'),
        },
        {
          find: 'react-dom/client',
          replacement: path.resolve(__dirname, './src/shims/react-dom-client.ts'),
        },
      ],
    },
    server: {
      host: '0.0.0.0',
      open: false,
      proxy: {
        '/data-api': {
          target: dataApiProxyTarget,
          changeOrigin: true,
        },
        '/api': {
          target: apiProxyTarget,
          changeOrigin: true,
        },
      },
      hmr: {
        protocol: 'ws',
        host: '127.0.0.1',
        clientPort: 5173,
      },
    },
    build: {
      commonjsOptions: {
        ignoreTryCatch: false, // https://github.com/wbkd/react-flow/issues/1840
      },
      outDir: 'dist',
      chunkSizeWarningLimit: 650,
      sourcemap: false,
      rollupOptions: {
        output: {
          manualChunks: {
            vendor: chunk1,
            vendor1: chunk2,
            vendor2: chunk3,
            antdChunk: antdChunk,
          },
        },
      },
    },
    css: {
      preprocessorOptions: {
        less: {
          additionalData: `@import "/src/global.variable.less";`,
          javascriptEnabled: true,
          modifyVars: {
            'primary-color': '#0052d9',
            'primary-background': '#F0ECF9',
            'disabled-color': 'rgba(0, 0, 0, 0.5)',
            // 'tabs-ink-bar-color': 'linear-gradient(to right, #9F4CFC, #0019F4 )',
            'font-size-base': '12.6px',
            'font-size-lg': '14.4px',
            'font-size-sm': '11.5px',
            'menu-item-font-size': '12.6px',
            'menu-item-height': '36px',
            'menu-inline-toplevel-item-height': '36px',
            'height-base': '29px',
            'height-lg': '36px',
            'height-sm': '22px',
            'padding-lg': '20px',
            'padding-md': '14px',
            'padding-sm': '10px',
            'padding-xs': '6px',
            'card-padding-base': '18px',
            'card-head-padding': '12px',
            'card-head-font-size': '14px',
            'table-padding-vertical': '11px',
            'table-padding-horizontal': '12px',
            'table-font-size': '12.6px',
            'tabs-title-font-size': '13px',
            'tabs-horizontal-padding': '10px 0',
            'tabs-horizontal-gutter': '24px',
            'radio-button-checked-bg': '#ebf1fb',
            'form-item-margin-bottom': '14px',
            'modal-body-padding': '18px',
            'drawer-body-padding': '16px',
            'font-family': 'Helvetica Neue,sans-serif,PingFangSC-Regular,microsoft yahei ui,microsoft yahei,simsun,"sans-serif"',
            'text-color': '#333',
            'table-row-hover-bg': '#f3f4f6',
            // 'table-header-bg': '#f0f0f0',
            // 'select-selection-item-bg': '#EAE6F3',
            // 'select-selection-item-border-color': '#0052d9',
            'menu-item-color': '#8C8C8C',
            'menu-inline-submenu-bg': '#f0f0f0',
            'menu-bg': '#f0f0f0',
            'checkbox-check-bg': '#fff',
            'checkbox-check-color': '#0052d9',
            'checkbox-color': 'fade(@checkbox-check-color, 10)',
            'btn-padding-horizontal-base': '10px',
            'btn-default-hover-border': '#0052d9',
          },
        },
      },
    },
    /**
     * @document https://github.com/ant-design/pro-components/issues/5762
     */
    optimizeDeps: {
      // 显式让 vite 预构建 chat 相关依赖,确保命中下面的 esbuild alias 插件
      include: ['@tdesign-react/chat', 'tdesign-web-components'],
      esbuildOptions: {
        plugins: [
          {
            // 在依赖预构建阶段(esbuild),把 react-dom/client 重定向到本地 shim
            // 这是因为 vite 的 resolve.alias 不会自动作用到 esbuild 的 dep 预构建
            name: 'alias-react-dom-client',
            setup(build) {
              build.onResolve({ filter: /^react-dom\/client$/ }, () => ({
                path: path.resolve(__dirname, './src/shims/react-dom-client.ts'),
              }));
            },
          },
        ],
      },
    },
  };
});
