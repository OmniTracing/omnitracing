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
import { message } from 'antd';
import React, { ReactNode, Component } from 'react';
import { useLocation } from 'react-router-dom';
import { IStore } from '@/store/common';
import { parseRange } from '@/components/TimeRangePicker';
export { getDefaultDatasourceValue, setDefaultDatasourceValue } from './datasource';
import moment from 'moment';

export const isPromise = (obj) => {
  return !!obj && (typeof obj === 'object' || typeof obj === 'function') && typeof obj.then === 'function';
};

export const download = function (stringList: Array<string> | string, name: string = 'download.txt') {
  const element = document.createElement('a');
  const file = new Blob([Array.isArray(stringList) ? stringList.join('\r\n') : stringList], { type: 'text/plain' });
  element.href = URL.createObjectURL(file);
  element.download = name;
  document.body.appendChild(element);
  element.click();
};

/**
 * 将文本添加到剪贴板
 */
export const copyToClipBoard = (text: string, t, spliter?: string): boolean => {
  const fakeElem = document.createElement('textarea');
  fakeElem.style.border = '0';
  fakeElem.style.padding = '0';
  fakeElem.style.margin = '0';
  fakeElem.style.position = 'absolute';
  fakeElem.style.left = '-9999px';
  const yPosition = window.pageYOffset || document.documentElement.scrollTop;
  fakeElem.style.top = `${yPosition}px`;
  fakeElem.setAttribute('readonly', '');
  fakeElem.value = text;

  document.body.appendChild(fakeElem);
  fakeElem.select();
  let succeeded;
  try {
    succeeded = document.execCommand('copy');
    if (spliter && text.includes(spliter)) {
      message.success(`${t('复制')}${text.split('\n').length}${t('条数据到剪贴板')}`);
    } else {
      message.success(t('复制到剪贴板'));
    }
  } catch (err) {
    message.error(t('复制失败'));
    succeeded = false;
  }
  if (succeeded) {
    document.body.removeChild(fakeElem);
  }
  return succeeded;
};

export const copy2ClipBoard = (text: string, silent = false): boolean => {
  const fakeElem = document.createElement('textarea');
  fakeElem.style.border = '0';
  fakeElem.style.padding = '0';
  fakeElem.style.margin = '0';
  fakeElem.style.position = 'absolute';
  fakeElem.style.left = '-9999px';
  const yPosition = window.pageYOffset || document.documentElement.scrollTop;
  fakeElem.style.top = `${yPosition}px`;
  fakeElem.setAttribute('readonly', '');
  fakeElem.value = text;

  document.body.appendChild(fakeElem);
  fakeElem.select();
  let succeeded;
  try {
    succeeded = document.execCommand('copy');
    !silent && message.success('复制到剪贴板');
  } catch (err) {
    message.error('复制失败');
    succeeded = false;
  }
  if (succeeded) {
    document.body.removeChild(fakeElem);
  }
  return succeeded;
};

export function formatTrim(s: string) {
  out: for (var n = s.length, i = 1, i0 = -1, i1; i < n; ++i) {
    switch (s[i]) {
      case '.':
        i0 = i1 = i;
        break;

      case '0':
        if (i0 === 0) i0 = i;
        i1 = i;
        break;

      default:
        if (i0 > 0) {
          if (!+s[i]) break out;
          i0 = 0;
        }
        break;
    }
  }
  return i0 > 0 ? s.slice(0, i0) + s.slice(i1 + 1) : s;
}
interface Route {
  path: string;
  component: JSX.Element | Component;
}
export interface Entry {
  menu?: {
    weight?: number;
    content: ReactNode;
  };
  routes: Route[];
  module?: IStore<any>;
}

export const dynamicPackages = (): Entry[] => {
  const Packages = import.meta.globEager('../Packages/*/entry.tsx');
  return Object.values(Packages).map((obj: any) => obj?.default);
};

export const generateID = (): string => {
  return `_${Math.random().toString(36).substr(2, 9)}`;
};

// https://github.com/n9e/fe-v5/issues/72 修改 withByte 默认为 false
export const sizeFormatter = (
  val,
  fixedCount = 2,
  { withUnit = true, withByte = false, trimZero = false, convertNum = 1024 } = {
    withUnit: true,
    withByte: false,
    trimZero: false,
    convertNum: 1024 | 1000,
  },
) => {
  const size = val ? Number(val) : 0;
  let result;
  let unit = '';

  if (size < 0) {
    result = 0;
  } else if (size < convertNum) {
    result = size.toFixed(fixedCount);
  } else if (size < convertNum * convertNum) {
    result = (size / convertNum).toFixed(fixedCount);
    unit = 'K';
  } else if (size < convertNum * convertNum * convertNum) {
    result = (size / convertNum / convertNum).toFixed(fixedCount);
    unit = 'M';
  } else if (size < convertNum * convertNum * convertNum * convertNum) {
    result = (size / convertNum / convertNum / convertNum).toFixed(fixedCount);
    unit = 'G';
  } else if (size < convertNum * convertNum * convertNum * convertNum * convertNum) {
    result = (size / convertNum / convertNum / convertNum / convertNum).toFixed(fixedCount);
    unit = 'T';
  }

  trimZero && (result = parseFloat(result));
  withUnit && (result = `${result}${unit}`);
  withByte && (result = `${result}B`);
  return result;
};

export function useQuery() {
  const { search } = useLocation();
  return React.useMemo(() => new URLSearchParams(search), [search]);
}

export function warning(message: string) {
  // Support uglify
  if (process.env.NODE_ENV !== 'production' && console !== undefined) {
    console.error(`Warning: ${message}`);
  }
}

export function formatTime(record) {
  let { closeTime, startTime, recoverTime } = record;
  let endTime = closeTime ? closeTime : recoverTime ? recoverTime : Math.round(new Date().getTime() / 1000);
  let seconds = endTime - startTime;
  let days = Math.floor(seconds / (3600 * 24)); // 将秒数除以每小时的秒数（3600）再乘以每天的小时数（24）得到天数
  seconds %= 86400; // 取模运算获取不足1天的秒数部分

  var hours = Math.floor(seconds / 3600); // 将秒数除以每小时的秒数（3600）得到小时数
  seconds %= 3600; // 取模运算获取不足1小时的秒数部分

  var minutes = Math.floor(seconds / 60); // 将秒数除以每分钟的秒数（60）得到分钟数
  seconds %= 60; // 取模运算获取不足1分钟的秒数部分

  let str = '';

  if (days > 0) {
    str += `${days}天`;
  }

  if (hours > 0) {
    str += `${hours}小时`;
  }

  if (minutes > 0) {
    str += `${minutes}分钟`;
  }

  if (days === 0 && hours === 0) {
    str += `${Math.round(seconds)}秒`;
  }

  return str;
}

export const formatTime2 = (msTime) => {
  let seconds: any = Math.floor(new Date().getTime() / 1000 - msTime);

  let days = Math.floor(seconds / (3600 * 24)); // 将秒数除以每小时的秒数（3600）再乘以每天的小时数（24）得到天数
  seconds %= 86400; // 取模运算获取不足1天的秒数部分

  var hours = Math.floor(seconds / 3600); // 将秒数除以每小时的秒数（3600）得到小时数
  seconds %= 3600; // 取模运算获取不足1小时的秒数部分

  var minutes = Math.floor(seconds / 60); // 将秒数除以每分钟的秒数（60）得到分钟数
  seconds %= 60; // 取模运算获取不足1分钟的秒数部分

  let str = '';

  if (days > 0) {
    str += `${days}天`;
  }

  if (hours > 0) {
    str += `${hours}小时`;
  }

  if (days === 0 && minutes > 0) {
    str += `${minutes}分钟`;
  }

  if (days === 0 && hours === 0) {
    str += `${Math.round(seconds)}秒`;
  }

  return str;
};

export function formateDate(time) {
  var t = new Date(time * 1000);
  let addZero = (val) => {
    return val < 10 ? '0' + val : val;
  };
  return `${t.getMonth() + 1}月${t.getDate()}日 ${addZero(t.getHours())}:${addZero(t.getMinutes())}:${addZero(t.getSeconds())}`;
}

export const secondToDate = (second: string) => {
  return moment(second).format('YYYY-MM-DD HH:mm:ss');
};

export const formateMs = (ms: number) => {
  if (ms < 1000) {
    return `${ms}ms`;
  } else if (ms < 60 * 1000) {
    return `${(ms / 1000).toFixed(1)}s`;
  } else if (ms < 60 * 60 * 1000) {
    return `${(ms / (60 * 1000)).toFixed(1)}m`;
  } else if (ms < 24 * 60 * 60 * 1000) {
    return `${(ms / (60 * 60 * 1000)).toFixed(1)}h`;
  } else {
    return `${(ms / (24 * 60 * 60 * 1000)).toFixed(1)}d`;
  }
};

export function toPercentageRound(num) {
  const percentage = Math.round(num * 1000) / 10; // 先乘以1000再除以10，保留一位小数
  return `${percentage}%`;
}

/**
 * 更新 localStorage 中存储的对象的指定键值
 * @param {string} storageKey - localStorage 的键名
 * @param {string} targetKey - 要修改的对象键名
 * @param {any} newValue - 新的键值
 * @param {boolean} [strictMode=false] - 严格模式（不存在时抛出错误）
 */
export function updateLocalStorageKey(storageKey, targetKey, newValue) {
  try {
    // 1. 读取数据
    const storedData = localStorage.getItem(storageKey);

    // 处理键不存在的情况
    if (storedData === null) {
      localStorage.setItem(storageKey, JSON.stringify({ [targetKey]: newValue }));
      return;
    }

    // 2. 解析并修改数据
    const dataObj = JSON.parse(storedData);
    if (typeof dataObj !== 'object' || dataObj === null) {
      throw new Error(`存储的数据不是对象`);
    }
    dataObj[targetKey] = newValue;

    // 3. 保存数据
    localStorage.setItem(storageKey, JSON.stringify(dataObj));
  } catch (error) {
    console.error('更新失败:', error);
  }
}

export function updateMultipleKeys(storageKey, updates) {
  const data = JSON.parse(localStorage.getItem(storageKey) || '{}') || {};
  Object.assign(data, updates);
  localStorage.setItem(storageKey, JSON.stringify(data));
}

/**
 * 将数组中指定键值等于目标值的元素排在最前面，其余元素保持原有顺序
 * @param {Array} arr - 要排序的对象数组
 * @param {string} key - 目标键名
 * @param {*} targetValue - 目标键值 (例如 1)
 * @returns {Array} - 排序后的新数组
 */
export function sortByKeyValue(arr, key, targetValue) {
  // 创建带索引的映射数组，保留原始顺序
  const mapped = arr.map((item, index) => ({ index, value: item }));

  // 排序逻辑
  mapped.sort((a, b) => {
    const aMatch = a.value[key] === targetValue;
    const bMatch = b.value[key] === targetValue;

    // 优先排序匹配项，非匹配项按原顺序排列
    if (aMatch && !bMatch) return -1;
    if (!aMatch && bMatch) return 1;
    return a.index - b.index; // 稳定排序
  });

  // 提取排序后的值
  return mapped.map((item) => item.value);
}

export function convertToSeconds(timeStr) {
  // 定义单位与秒的换算比例
  const unitMap = {
    h: 3600, // 1小时 = 3600秒
    m: 60, // 1分钟 = 60秒
    s: 1, // 1秒 = 1秒
  };

  // 使用正则表达式匹配数值和单位（支持整数和小数）
  const match = timeStr.match(/^(\d+(\.\d+)?)([hms])$/);

  if (!match) {
    throw new Error(`无效的时间格式: ${timeStr}，请使用类似 "1h"、"2.5m"、"30s" 的格式`);
  }

  const value = parseFloat(match[1]); // 提取数值部分
  const unit = match[3]; // 提取单位部分

  // 计算总秒数并返回
  return value * unitMap[unit];
}

/**
 * 校验字符串是否符合四则运算表达式格式
 * 支持：数字（整数/小数）、+、-、*、/、()、空格
 * 不支持：负数、连续运算符、不匹配的括号等
 * @param {string} expression - 待校验的运算表达式
 * @returns {boolean} 是否符合格式
 */
/**
 * 分步校验四则运算表达式（替代超长正则）
 * 支持：整数、小数、正负号、+、-、*、/、()、空格
 */
export const validateArithmeticExpression = (expr) => {
  // 步骤1：移除所有空格
  const str = expr.replace(/\s+/g, '');
  if (str.length === 0) return false;

  // 步骤2：校验字符合法性（允许数字、运算符、括号、逗号、$、中文、字母、下划线）
  if (!/^[0-9+\-*/().,$\w\u4e00-\u9fa5]+$/.test(str)) {
    return false; // 包含非法字符
  }

  // 步骤3：拆分token（数字、变量、函数名、运算符、括号、逗号）
  // 变量规则：以$开头，后跟中文、字母、数字或下划线（如$计数、$0、$var_1、$中文2）
  // 函数名规则：以中文、字母或下划线开头，后跟中文、字母、数字或下划线（如max、min、avg）
  const tokens = str.match(/(\d+\.?\d*|\.\d+|\$[\u4e00-\u9fa5a-zA-Z0-9_]+|[\u4e00-\u9fa5a-zA-Z_][\u4e00-\u9fa5a-zA-Z0-9_]*|[-+*/()]|,)/g);
  if (!tokens || tokens.join('') !== str) return false;

  const operators = new Set(['+', '-', '*', '/']);
  // 函数名：以中文、字母或下划线开头
  const isFuncName = (t) => /^[\u4e00-\u9fa5a-zA-Z_]/.test(t);
  let prevToken: any = null;

  for (let i = 0; i < tokens.length; i++) {
    const token = tokens[i];

    if (token === '(') {
      // 左括号前只能是运算符、另一个左括号或函数名
      if (prevToken && !operators.has(prevToken) && prevToken !== '(' && !isFuncName(prevToken)) {
        return false;
      }
    } else if (token === ')') {
      // 右括号前只能是数字、变量或另一个右括号
      if (!prevToken || operators.has(prevToken) || prevToken === '(' || prevToken === ',') {
        return false;
      }
    } else if (token === ',') {
      // 逗号前只能是数字、变量或右括号（函数参数分隔符）
      if (!prevToken || operators.has(prevToken) || prevToken === '(' || prevToken === ',') {
        return false;
      }
    } else if (operators.has(token)) {
      // 运算符前不能是运算符或左括号（正负号除外）
      if (!prevToken || operators.has(prevToken) || prevToken === '(') {
        // 允许正负号：仅+/-，且前为开头或左括号
        if (!(['+', '-'].includes(token) && (prevToken === '(' || !prevToken))) {
          return false;
        }
      }
    } else if (token.startsWith('$')) {
      // 变量前不能是数字、变量或右括号
      if (prevToken && !operators.has(prevToken) && prevToken !== '(' && prevToken !== ',') {
        return false;
      }
    } else if (isFuncName(token)) {
      // 函数名前不能是数字、变量或右括号，且后必须紧跟左括号
      if (prevToken && !operators.has(prevToken) && prevToken !== '(' && prevToken !== ',') {
        return false;
      }
      if (tokens[i + 1] !== '(') return false; // 函数名后必须跟左括号
    } else {
      // 数字前不能是数字、变量或右括号
      if (prevToken && !operators.has(prevToken) && prevToken !== '(' && prevToken !== ',') {
        return false;
      }
    }
    prevToken = token;
  }

  // 步骤4：最后一个字符不能是运算符、左括号或逗号
  if (operators.has(prevToken) || prevToken === '(' || prevToken === ',') {
    return false;
  }

  // 步骤5：校验括号平衡
  let bracketBalance = 0;
  for (const char of str) {
    if (char === '(') bracketBalance++;
    else if (char === ')') bracketBalance--;
    if (bracketBalance < 0) return false; // 右括号不能超前
  }
  return bracketBalance === 0; // 括号必须完全匹配
};

export const updateCurrentUrlWithParams = (params, replace = true) => {
  // 解析当前URL
  const urlObj = new URL(window.location.href);
  const searchParams = new URLSearchParams(urlObj.search);

  searchParams.delete('json');

  // 处理参数：支持对象（序列化为JSON）
  Object.entries(params).forEach(([key, value]) => {
    if (key === 'json') return;
    if (value === null || value === undefined) {
      // 移除参数
      searchParams.delete(key);
    } else if (typeof value === 'object' && value !== null && !Array.isArray(value)) {
      // 对象类型：序列化为JSON字符串
      try {
        const jsonStr = JSON.stringify(value);
        searchParams.set(key, jsonStr);
      } catch (e) {
        console.error(`参数${key}序列化失败:`, e);
      }
    } else if (Array.isArray(value)) {
      // 数组类型：特殊处理为逗号分隔字符串（或JSON序列化）
      // 根据需求选择：这里使用JSON序列化保留数组结构
      try {
        const jsonStr = JSON.stringify(value);
        searchParams.set(key, jsonStr);
      } catch (e) {
        console.error(`数组参数${key}序列化失败:`, e);
      }
    } else {
      // 基本类型：直接转换为字符串
      const paramValue = typeof value === 'string' ? value : String(value);
      searchParams.set(key, paramValue);
    }
  });

  // 更新查询参数
  urlObj.search = searchParams.toString();
  const newUrl = urlObj.toString();

  // 无刷新更新URL
  if (replace) {
    window.history.replaceState({}, document.title, newUrl);
  } else {
    window.history.pushState({}, document.title, newUrl);
  }

  return newUrl;
};

export const getParamsFromUrl = () => {
  const searchParams = new URLSearchParams(window.location.search);
  const params = {};

  searchParams.forEach((value, key) => {
    // 尝试解析为JSON（处理对象和数组）
    try {
      // 先判断是否为JSON格式
      if ((value.startsWith('{') && value.endsWith('}')) || (value.startsWith('[') && value.endsWith(']'))) {
        params[key] = JSON.parse(value);
        return;
      }
    } catch (e) {
      // 不是JSON则作为普通字符串处理
    }

    // 处理数字类型
    if (!isNaN(Number(value)) && value !== '') {
      params[key] = Number(value);
    }
    // 处理布尔类型
    else if (value === 'true') {
      params[key] = true;
    } else if (value === 'false') {
      params[key] = false;
    }
    // 普通字符串
    else {
      params[key] = value;
    }
  });

  return params;
};

export const getTimeRange = (timeRange) => {
  let parseTime = parseRange(timeRange);
  const start = moment(parseTime.start).unix();
  const end = moment(parseTime.end).unix();
  return [start, end];
};

/**
 * 判断值是否为纯普通对象（{}）
 * @param {any} val 待判断的值
 * @returns {boolean}
 */
export const isPlainObject = (val) => {
  // 第一步：排除 null、原始类型、函数
  if (val === null || typeof val !== 'object') return false;
  // 第二步：通过原型链判断是否为 Object 构造的纯对象（排除数组/日期/正则等）
  const proto = Object.getPrototypeOf(val);
  return proto === Object.prototype || proto === null; // 兼容 Object.create(null) 场景
};
