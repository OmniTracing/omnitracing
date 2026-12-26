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
import React from 'react';
import ReactDOM from 'react-dom';
import { initOtelWeb } from './otel';
import { i18nInit } from './i18n'; // loaded and initialized first
import App from './App';
import { I18nextProvider } from 'react-i18next';

initOtelWeb();

// 全局屏蔽主动取消请求（AbortController.abort）产生的良性 AbortError，
// 避免「Uncaught (in promise) AbortError: signal is aborted without reason」
// 这类未捕获的 Promise 拒绝污染控制台。只屏蔽 signal 被取消的情况，不影响其他真实错误。
window.addEventListener('unhandledrejection', (event) => {
  const reason = event.reason;
  const name = reason?.name || '';
  const message = reason?.message || String(reason || '');

  if (name === 'AbortError' || /abort|signal is aborted/i.test(message)) {
    event.preventDefault();
  }
});

ReactDOM.render(
  <I18nextProvider i18n={i18nInit}>
    <App />
  </I18nextProvider>,
  document.getElementById('root'),
);
