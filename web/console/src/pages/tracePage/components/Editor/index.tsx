import React, { useState, useEffect, forwardRef, useImperativeHandle, useCallback } from 'react';
import MonacoEditor from '@monaco-editor/react';
import yaml from 'js-yaml'; // 用于 YAML 解析和校验（可选）

interface Iprops {
  content: string;
  className?: string;
}

const YamlEditor = forwardRef((props: Iprops, ref) => {
  const [value, setValue] = useState('');
  const { content, className } = props;

  useImperativeHandle(ref, () => ({
    getValue: () => {
      return value;
    },
  }));

  useEffect(() => {
    setValue(content);
  }, [content]);

  // 处理内容变化（校验 YAML 合法性）
  const handleChange = (newValue: string) => {
    setValue(newValue);
    try {
      yaml.load(newValue); // 校验 YAML 格式（可选）
    } catch (error) {
      console.error('YAML 格式错误:', error);
    }
  };

  return (
    <div style={{ border: '1px solid #ccc' }} className={className}>
      <MonacoEditor
        height='100%'
        language='yaml' // 指定为 YAML 语言模式（自动语法高亮）
        theme='vs-dark' // 主题（可选：vs, vs-dark, hc-black）
        value={value}
        onChange={handleChange}
        options={{
          lineNumbers: 'on', // 显示行号（可选：'off', 'relative'）
          minimap: { enabled: false }, // 关闭小地图（可选）
          automaticLayout: true, // 自动适应容器大小
          fontSize: 14, // 字体大小
          tabSize: 2, // 缩进空格数（YAML 推荐 2 空格）
        }}
      />
    </div>
  );
});

export default YamlEditor;
