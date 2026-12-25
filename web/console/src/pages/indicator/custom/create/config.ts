export const SOURCEMAP = {
  SYSTEM: '系统指标',
  CUSTOM: '自定义指标',
};

export const METRICTYPEMAP = {
  SIMPLE: '简单指标',
  COMPLEX: '复合指标',
};

export const getUnitValues = (data, targetValue) => {
  // 遍历顶层分类
  for (const category of data) {
    // 检查当前分类下的units是否包含目标value
    const targetUnit = category.units.find((unit) => unit.code === targetValue);

    if (targetUnit) {
      // 找到目标，返回完整路径：[分类code, 单位code]
      return [category.code, targetUnit.code];
    }
  }

  // 未找到目标
  return [];
};
