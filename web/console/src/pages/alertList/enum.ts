export const statusEnum = {
  triggered: '待处理',
  processing: '处理中',
  closed: '已关闭',
  ok: '已恢复',
};

export const statusImg = {
  triggered: '/image/alert-status/wait.svg',
  processing: '/image/alert-status/loading.svg',
  closed: '/image/alert-status/close.svg',
  ok: '/image/alert-status/close.svg',
};

export const recoverEnum = {
  success: '/image/alert-status/close.svg',
  fail: '/image/alert-status/fail.svg',
};

export const statusColor = {
  triggered: '#009d00',
  processing: '',
  closed: '已关闭',
};
