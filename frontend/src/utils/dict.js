export const STATUS_LABEL = {
  UNPAID: '待支付',
  BOOKED: '已预约',
  CHECKED_IN: '候诊中',
  IN_VISIT: '就诊中',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
  NO_SHOW: '爽约'
}

export const PAY_LABEL = {
  UNPAID: '待支付',
  PAID: '已支付',
  REFUNDED: '已退款',
  CLOSED: '已关闭'
}

export const TYPE_LABEL = {
  BOOKED: '预约成功',
  CANCELLED: '预约取消',
  REFUND: '退款',
  PAY_TIMEOUT: '支付超时',
  CHECK_IN: '签到',
  QUEUE_CALL: '叫号提醒',
  QUEUE_SOON: '即将轮到',
  PASSED: '过号',
  DAY_BEFORE: '就诊前提醒',
  HOUR_BEFORE: '就诊前提醒',
  NO_SHOW: '爽约',
  FOLLOW_UP: '复诊提醒',
  COMPLETED: '就诊完成'
}

export const URGENCY_LABEL = {
  NORMAL: '一般',
  PRIORITY: '优先',
  EMERGENCY: '急症'
}

export const ROLE_LABEL = {
  PATIENT: '患者',
  DOCTOR: '医生',
  ADMIN: '管理员'
}

export const CHRONIC_TAGS = ['高血压', '糖尿病', '冠心病', '脑卒中', '慢阻肺', '哮喘']
export const RELATIONSHIPS = ['本人', '父母', '子女', '配偶', '其他']
export const SYMPTOM_TAGS = ['发热', '咳嗽', '头晕', '头痛', '腹痛', '胸痛', '外伤', '牙痛', '失眠', '月经']

/** 与后端 clinic.booking 默认值一致，仅用于文案。判断仍以接口返回为准。 */
export const BOOKING_RULE = {
  holdMinutes: 10,
  maxPerDay: 3,
  noshowLimit: 3,
  noshowWindowDays: 90,
  followUpDays: 30
}

/**
 * 候诊中在契约里的 statusLabel 是「候诊中」。
 * 页面同时展示「已签到」，方便和签到动作对应。
 */
export function statusTags(status) {
  const map = {
    UNPAID: [{ label: '待支付', type: 'warning' }],
    BOOKED: [{ label: '已预约', type: 'primary' }],
    CHECKED_IN: [
      { label: '已签到', type: 'success' },
      { label: '候诊中', type: 'success' }
    ],
    IN_VISIT: [{ label: '就诊中', type: 'warning' }],
    COMPLETED: [{ label: '已完成', type: 'info' }],
    CANCELLED: [{ label: '已取消', type: 'info' }],
    NO_SHOW: [{ label: '爽约', type: 'danger' }]
  }
  return map[status] || [{ label: status || '未知', type: 'info' }]
}

export const APPOINTMENT_FILTERS = [
  { label: '全部', value: '' },
  { label: '待支付', value: 'UNPAID' },
  { label: '已预约', value: 'BOOKED' },
  { label: '已签到/候诊中', value: 'CHECKED_IN' },
  { label: '就诊中', value: 'IN_VISIT' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '已取消', value: 'CANCELLED' },
  { label: '爽约', value: 'NO_SHOW' }
]

/** 这些推送用通知条弹出，其余只更新消息中心。 */
export const POPUP_TYPES = new Set([
  'QUEUE_CALL',
  'QUEUE_SOON',
  'BOOKED',
  'CANCELLED',
  'REFUND',
  'DAY_BEFORE',
  'HOUR_BEFORE',
  'PAY_TIMEOUT',
  'PASSED',
  'NO_SHOW'
])
