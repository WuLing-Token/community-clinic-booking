import {
  addDays,
  addMinutes,
  eachDate,
  hm,
  nowDateTime,
  todayStr,
  weekdayLabel,
  weekdayOf
} from '../utils/datetime'
import { PAY_LABEL, STATUS_LABEL, TYPE_LABEL, URGENCY_LABEL } from '../utils/dict'

/**
 * 本地演示数据。形状与 docs/api.md 对齐，刷新后仍保留当天的操作。
 * 只在 VITE_USE_MOCK=true 时被请求适配器调用。
 */
const KEY = 'clinic-mock-db-v2'
const HOLD_MINUTES = 10
const MAX_PER_DAY = 3
const NOSHOW_LIMIT = 3
const NOSHOW_WINDOW = 90
const FOLLOW_UP_DAYS = 30
const ACTIVE = ['UNPAID', 'BOOKED', 'CHECKED_IN', 'IN_VISIT']

const listeners = new Set()
let channel = null
let cache = null
const memory = new Map()

function ok(data) {
  return { code: 0, message: 'ok', data }
}

function fail(code, message) {
  return { code, message, data: null }
}

function deny(from, to) {
  return fail(400, `不允许的状态变更：${STATUS_LABEL[from] || from} → ${STATUS_LABEL[to] || to}`)
}

function storageBox() {
  try {
    if (typeof localStorage === 'undefined') return null
    localStorage.setItem(KEY + ':probe', '1')
    localStorage.removeItem(KEY + ':probe')
    return localStorage
  } catch {
    return null
  }
}

function readRaw() {
  const box = storageBox()
  if (box) return box.getItem(KEY)
  return memory.has(KEY) ? memory.get(KEY) : null
}

function writeRaw(text) {
  const box = storageBox()
  if (box) box.setItem(KEY, text)
  else memory.set(KEY, text)
}

function removeRaw() {
  const box = storageBox()
  if (box) box.removeItem(KEY)
  else memory.delete(KEY)
}

function save(db) {
  cache = db
  writeRaw(JSON.stringify(db))
}

function getDb() {
  if (cache) return cache
  const raw = readRaw()
  if (raw) {
    try {
      const parsed = JSON.parse(raw)
      if (parsed?.v === 2 && parsed.anchor === todayStr()) {
        cache = parsed
        return cache
      }
    } catch {
      // 损坏的缓存直接重播种
    }
  }
  cache = buildSeed()
  save(cache)
  return cache
}

export function resetMock() {
  cache = null
  removeRaw()
  getDb()
}

function ensureChannel() {
  if (channel || typeof BroadcastChannel === 'undefined') return
  try {
    channel = new BroadcastChannel('clinic-mock-sse')
    channel.onmessage = (event) => listeners.forEach((fn) => fn(event.data))
  } catch {
    channel = null
  }
}

export function subscribeMock(fn) {
  ensureChannel()
  listeners.add(fn)
  return () => listeners.delete(fn)
}

function emit(packet) {
  ensureChannel()
  listeners.forEach((fn) => fn(packet))
  try {
    channel?.postMessage(packet)
  } catch {
    // 个别环境没有 BroadcastChannel
  }
}

function encodeToken(payload) {
  const bytes = new TextEncoder().encode(JSON.stringify(payload))
  let binary = ''
  bytes.forEach((item) => {
    binary += String.fromCharCode(item)
  })
  return `mock.${btoa(binary)}`
}

export function parseToken(token) {
  if (!token || !String(token).startsWith('mock.')) return null
  try {
    const binary = atob(String(token).slice(5))
    const bytes = Uint8Array.from(binary, (ch) => ch.charCodeAt(0))
    const data = JSON.parse(new TextDecoder().decode(bytes))
    if (!data?.exp || data.exp < Date.now()) return null
    const db = getDb()
    const user = db.users.find((item) => item.id === data.userId && item.status === 'ACTIVE')
    if (!user || user.role !== data.role) return null
    return { userId: user.id, username: user.username, realName: user.realName, role: user.role }
  } catch {
    return null
  }
}

function sessionOf(user) {
  return {
    token: encodeToken({
      userId: user.id,
      username: user.username,
      realName: user.realName,
      role: user.role,
      exp: Date.now() + 72 * 3600 * 1000
    }),
    userId: user.id,
    username: user.username,
    realName: user.realName,
    role: user.role
  }
}

function blank() {
  return {
    v: 2,
    anchor: todayStr(),
    seq: {
      user: 0, doctor: 0, visitor: 0, department: 0, template: 0,
      schedule: 0, slot: 0, appointment: 0, message: 0, payment: 0, noshow: 0, rule: 0
    },
    users: [],
    doctors: [],
    visitors: [],
    departments: [],
    templates: [],
    schedules: [],
    appointments: [],
    messages: [],
    payments: [],
    noshows: [],
    rules: []
  }
}

function toMin(time) {
  const [h, m] = time.split(':').map(Number)
  return h * 60 + m
}

function fromMin(mins) {
  const h = Math.floor(mins / 60)
  const m = mins % 60
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:00`
}

function hms(value) {
  const text = String(value || '')
  if (/^\d{2}:\d{2}:\d{2}$/.test(text)) return text
  if (/^\d{2}:\d{2}$/.test(text)) return `${text}:00`
  return ''
}

function round1(value) {
  return Math.round(value * 10) / 10
}

function num(value) {
  if (value === undefined || value === null || value === '') return undefined
  const n = Number(value)
  return Number.isFinite(n) ? n : undefined
}

function buildSeed() {
  const db = blank()
  const today = todayStr()
  db.departments = [
    dept(1, '全科', 'GP', '常见病、多发病和慢病随访', '社区门诊1楼', 10, 1),
    dept(2, '内科', 'IM', '呼吸、消化和心血管常见病', '社区门诊2楼', 15, 2),
    dept(3, '外科', 'SG', '外伤处理和小清创', '社区门诊2楼', 15, 3),
    dept(4, '儿科', 'PD', '儿童呼吸道和消化道疾病', '社区门诊3楼', 10, 4),
    dept(5, '妇科', 'GY', '妇科常见病和孕期咨询', '社区门诊3楼', 15, 5),
    dept(6, '中医科', 'TCM', '中医内科和体质调理', '社区门诊4楼', 20, 6),
    dept(7, '口腔科', 'DT', '牙痛、拔牙和口腔检查', '社区门诊1楼', 25, 7),
    dept(8, '急诊科', 'ER', '急症分诊指引，线上不放号，请直接到诊', '急诊门口', 0, 8)
  ]
  db.users = [
    user(1, 'admin', 'admin123', 'ADMIN', '系统管理员', '13800000000', 'admin@clinic.local', null, null),
    user(2, 'doctor_zhang', 'doctor123', 'DOCTOR', '张伟', '13800001001', null, '男', 45),
    user(3, 'doctor_li', 'doctor123', 'DOCTOR', '李娜', '13800001002', null, '女', 38),
    user(4, 'doctor_wang', 'doctor123', 'DOCTOR', '王强', '13800001003', null, '男', 41),
    user(5, 'doctor_chen', 'doctor123', 'DOCTOR', '陈静', '13800001004', null, '女', 36),
    user(6, 'doctor_zhao', 'doctor123', 'DOCTOR', '赵敏', '13800001005', null, '女', 34),
    user(7, 'doctor_zhou', 'doctor123', 'DOCTOR', '周杰', '13800001006', null, '男', 47),
    user(8, 'doctor_sun', 'doctor123', 'DOCTOR', '孙丽', '13800001007', null, '女', 33),
    user(9, 'patient_wang', 'patient123', 'PATIENT', '王小明', '13800002001', null, '男', 56),
    user(10, 'patient_li', 'patient123', 'PATIENT', '李婷', '13800002002', null, '女', 32),
    user(11, 'patient_chen', 'patient123', 'PATIENT', '陈建国', '13800002011', null, '男', 68),
    user(12, 'patient_zhou', 'patient123', 'PATIENT', '周敏', '13800002012', null, '女', 29)
  ]
  db.doctors = [
    doctor(1, 2, 1, '主任医师', '全科诊疗、慢病管理', '从事社区全科十余年，擅长高血压、糖尿病随访。'),
    doctor(2, 3, 2, '副主任医师', '呼吸与消化', '擅长咳嗽、慢性胃炎等社区常见内科病。'),
    doctor(3, 4, 3, '主治医师', '外伤与小清创', '处理社区常见外伤、扭伤和换药。'),
    doctor(4, 5, 4, '副主任医师', '儿童常见病', '擅长小儿发热、咳嗽和腹泻。'),
    doctor(5, 6, 5, '主治医师', '妇科常见病', '月经不调和妇科常见病咨询。'),
    doctor(6, 7, 6, '主治医师', '中医调理', '失眠、脾胃不适和颈肩酸痛的中医调理。'),
    doctor(7, 8, 7, '主治医师', '牙体牙髓', '牙痛、智齿和口腔检查。')
  ]
  db.visitors = [
    visitor(1, 9, '王小明', '本人', '男', 56, '13800002001', true, ['高血压', '糖尿病'], '长期口服降压药和二甲双胍'),
    visitor(2, 9, '王小宝', '子女', '男', 6, '13800002001', false, [], ''),
    visitor(3, 10, '李婷', '本人', '女', 32, '13800002002', false, [], ''),
    visitor(4, 10, '李秀兰', '父母', '女', 60, '13800002003', true, ['高血压'], '社区慢病随访对象'),
    visitor(5, 11, '陈建国', '本人', '男', 68, '13800002011', true, ['高血压'], ''),
    visitor(6, 12, '周敏', '本人', '女', 29, '13800002012', false, [], '')
  ]
  db.seq.user = 12
  db.seq.doctor = 7
  db.seq.visitor = 6
  db.seq.department = 8

  const spec = [
    [1, [1, 2, 3, 4, 5, 6], 'AM', '08:00:00', '11:30:00'],
    [2, [1, 2, 3, 4, 5], 'AM', '08:00:00', '11:30:00'],
    [3, [1, 2, 3, 4, 5], 'PM', '14:00:00', '17:00:00'],
    [4, [1, 3, 5], 'AM', '08:00:00', '11:30:00'],
    [4, [2, 4], 'PM', '14:00:00', '17:00:00'],
    [5, [2, 4], 'AM', '08:00:00', '11:30:00'],
    [5, [1, 3, 5], 'PM', '14:00:00', '17:00:00'],
    [6, [1, 2, 3, 4, 5], 'PM', '14:00:00', '17:00:00'],
    [7, [1, 2, 3, 4, 5], 'AM', '08:00:00', '11:30:00']
  ]
  spec.forEach(([doctorId, days, period, start, end]) => {
    days.forEach((day) => addTemplate(db, doctorId, day, period, start, end))
  })
  for (let offset = -7; offset <= 7; offset += 1) {
    const workDate = addDays(today, offset)
    const weekday = weekdayOf(workDate)
    db.templates.forEach((tpl) => {
      if (tpl.enabled && tpl.weekday === weekday) addSchedule(db, tpl, workDate, 'PUBLISHED')
    })
  }
  // 张伟当天若没有模板（例如周日），补一条上午排班，保证工作站有队列。
  if (!db.schedules.some((item) => item.doctorId === 1 && item.workDate === today && item.period === 'AM')) {
    addSchedule(db, {
      doctorId: 1,
      departmentId: 1,
      startTime: '08:00:00',
      endTime: '11:30:00',
      slotMinutes: 30,
      capacity: 2,
      period: 'AM'
    }, today, 'PUBLISHED')
  }

  const checked = { status: 'CHECKED_IN', payStatus: 'PAID', checkInAt: `${today}T08:05:00` }
  bookAt(db, 1, today, 'AM', '08:00:00', 5, { ...checked, queueNo: 1, symptom: '咳嗽复查' })
  bookAt(db, 1, today, 'AM', '08:30:00', 1, { ...checked, queueNo: 2, symptom: '头晕，血压偏高', checkInAt: `${today}T08:20:00` })
  bookAt(db, 1, today, 'AM', '09:00:00', 6, { ...checked, queueNo: 3, symptom: '乏力', checkInAt: `${today}T08:40:00` })
  bookAt(db, 1, today, 'AM', '09:30:00', 5, { status: 'BOOKED', payStatus: 'PAID', symptom: '慢病配药' })
  bookAt(db, 1, today, 'AM', '09:30:00', 6, { status: 'BOOKED', payStatus: 'PAID', symptom: '咨询' })
  const showAp = bookAt(db, 1, today, 'AM', '11:00:00', 4, { status: 'BOOKED', payStatus: 'PAID', symptom: '高血压复诊' })

  const tomorrow = addDays(today, 1)
  bookAt(db, 1, tomorrow, 'AM', '08:00:00', 5, { status: 'BOOKED', payStatus: 'PAID', symptom: '复查' })
  bookAt(db, 1, tomorrow, 'AM', '08:00:00', 3, { status: 'BOOKED', payStatus: 'PAID', symptom: '咳嗽' })
  const tomorrowAp = bookAt(db, 1, tomorrow, 'AM', '08:30:00', 1, { status: 'BOOKED', payStatus: 'PAID', symptom: '头晕' })
  bookAt(db, 1, tomorrow, 'AM', '10:30:00', 2, {
    status: 'UNPAID',
    payStatus: 'UNPAID',
    symptom: '发热',
    holdExpireAt: addMinutes(nowDateTime(), 8)
  })

  let n = 0
  for (let offset = -6; offset <= -1; offset += 1) {
    const date = addDays(today, offset)
    ;[1, 2, 3, 4, 5, 6, 7].forEach((doctorId) => {
      const sch = db.schedules.find((item) => item.doctorId === doctorId && item.workDate === date)
      const slot = sch?.slots.find((item) => item.bookedCount < item.capacity)
      if (!sch || !slot) return
      n += 1
      const status = n % 6 === 0 ? 'NO_SHOW' : 'COMPLETED'
      place(db, sch, slot, db.visitors.find((item) => item.id === (n % 2 === 0 ? 5 : 6)), {
        status,
        payStatus: 'PAID',
        symptom: '历史随访',
        diagnosis: status === 'COMPLETED' ? '病情平稳，继续用药' : null,
        followUpDate: status === 'COMPLETED' ? addDays(date, 30) : null,
        finishedAt: status === 'COMPLETED' ? `${date}T11:00:00` : null,
        cancelReason: status === 'NO_SHOW' ? '超时未签到' : null,
        createdAt: `${date}T07:40:00`
      })
    })
  }
  const past = db.schedules.find((item) => item.doctorId === 1 && item.workDate < today && item.workDate >= addDays(today, -80))
  const pastSlot = past?.slots.find((item) => item.bookedCount < item.capacity)
  if (past && pastSlot) {
    place(db, past, pastSlot, db.visitors[0], {
      status: 'NO_SHOW',
      payStatus: 'PAID',
      symptom: '未到诊',
      cancelReason: '超时未签到',
      createdAt: `${past.workDate}T07:50:00`
    })
  }

  const wangToday = db.appointments.find((item) => item.userId === 9 && item.workDate === today && item.status === 'CHECKED_IN')
  addMessage(db, {
    userId: 9,
    type: 'BOOKED',
    title: '预约成功',
    content: '您已成功预约全科张伟医师，请按就诊时间到社区门诊1楼候诊。',
    appointmentId: wangToday?.id || null,
    readFlag: true,
    planTime: `${today}T07:00:00`,
    sentTime: `${today}T07:00:00`
  })
  addMessage(db, {
    userId: 9,
    type: 'CHECK_IN',
    title: '签到成功',
    content: `签到成功。${wangToday ? `您的排队号是 ${wangToday.queueNo}，请在候诊区等待叫号。` : '请在候诊区等待叫号。'}`,
    appointmentId: wangToday?.id || null,
    readFlag: true,
    planTime: `${today}T08:20:00`,
    sentTime: `${today}T08:20:00`
  })
  addMessage(db, {
    userId: 9,
    type: 'DAY_BEFORE',
    title: '就诊前提醒',
    content: tomorrowAp
      ? `您明天 ${hm(tomorrowAp.visitTime)} 有${tomorrowAp.departmentName} ${tomorrowAp.doctorName} 的号，请携带就诊卡提前到场。`
      : '您有即将到来的预约，请按时就诊。',
    appointmentId: tomorrowAp?.id || showAp?.id || null,
    readFlag: false
  })
  if (tomorrowAp) scheduleReminders(db, tomorrowAp)

  const ruleRows = [
    ['胸痛', 8, 100, 'EMERGENCY', true, null, null, null, '急症建议立即就医，请马上前往急诊，不要等待线上预约。'],
    ['胸闷', 8, 80, 'EMERGENCY', true, null, null, null, '急症建议立即就医，请马上前往急诊。'],
    ['呼吸困难', 8, 100, 'EMERGENCY', true, null, null, null, '急症建议立即就医。出现呼吸困难请立即线下就诊。'],
    ['昏迷', 8, 100, 'EMERGENCY', true, null, null, null, '急症建议立即就医。'],
    ['大出血', 8, 100, 'EMERGENCY', true, null, null, null, '急症建议立即就医。'],
    ['抽搐', 8, 90, 'EMERGENCY', true, null, null, null, '急症建议立即就医。'],
    ['咳嗽', 2, 25, 'NORMAL', false, null, null, null, null],
    ['发热', 2, 20, 'NORMAL', false, null, null, null, null],
    ['高血压', 2, 30, 'NORMAL', false, null, null, null, null],
    ['糖尿病', 2, 30, 'NORMAL', false, null, null, null, null],
    ['头晕', 2, 15, 'NORMAL', false, null, null, null, null],
    ['腹痛', 2, 15, 'PRIORITY', false, null, null, null, null],
    ['发热', 4, 35, 'NORMAL', false, null, 14, null, null],
    ['咳嗽', 4, 30, 'NORMAL', false, null, 14, null, null],
    ['腹泻', 4, 30, 'NORMAL', false, null, 14, null, null],
    ['外伤', 3, 35, 'NORMAL', false, null, null, null, null],
    ['扭伤', 3, 30, 'NORMAL', false, null, null, null, null],
    ['骨折', 3, 40, 'PRIORITY', false, null, null, null, null],
    ['月经', 5, 30, 'NORMAL', false, null, null, '女', null],
    ['痛经', 5, 25, 'NORMAL', false, null, null, '女', null],
    ['牙痛', 7, 40, 'NORMAL', false, null, null, null, null],
    ['牙龈', 7, 30, 'NORMAL', false, null, null, null, null],
    ['失眠', 6, 25, 'NORMAL', false, null, null, null, null],
    ['脾胃', 6, 25, 'NORMAL', false, null, null, null, null],
    ['乏力', 1, 15, 'NORMAL', false, null, null, null, null],
    ['复诊', 1, 20, 'NORMAL', false, null, null, null, null],
    ['头痛', 1, 15, 'NORMAL', false, null, null, null, null]
  ]
  ruleRows.forEach((row) => {
    db.rules.push({
      id: ++db.seq.rule,
      keyword: row[0],
      departmentId: row[1],
      weight: row[2],
      urgency: row[3],
      redFlag: row[4],
      minAge: row[5],
      maxAge: row[6],
      sex: row[7],
      enabled: true,
      advice: row[8]
    })
  })
  return db
}

function dept(id, name, code, description, location, regFee, sortOrder) {
  return { id, name, code, description, location, regFee, sortOrder, enabled: true }
}

function user(id, username, password, role, realName, phone, email, sex, age) {
  return { id, username, password, role, realName, phone, email, sex, age, idCard: null, status: 'ACTIVE' }
}

function doctor(id, userId, departmentId, title, specialty, introduction) {
  return { id, userId, departmentId, title, specialty, introduction, enabled: true }
}

function visitor(id, userId, name, relationship, sex, age, phone, chronicFlag, chronicTags, chronicNote) {
  return { id, userId, name, relationship, sex, age, phone, idCard: null, chronicFlag, chronicTags, chronicNote }
}

function addTemplate(db, doctorId, weekday, period, startTime, endTime, extra = {}) {
  const doctor = db.doctors.find((item) => item.id === doctorId)
  const tpl = {
    id: ++db.seq.template,
    doctorId,
    departmentId: doctor?.departmentId || extra.departmentId,
    weekday,
    period,
    startTime,
    endTime,
    slotMinutes: extra.slotMinutes || 30,
    capacity: extra.capacity || 2,
    enabled: extra.enabled !== false
  }
  db.templates.push(tpl)
  return tpl
}

function addSchedule(db, tpl, workDate, status) {
  const slots = []
  let cursor = toMin(tpl.startTime)
  const end = toMin(tpl.endTime)
  let index = 1
  while (cursor < end) {
    let next = cursor + tpl.slotMinutes
    if (next <= cursor || next > end) next = end
    slots.push({
      id: ++db.seq.slot,
      slotIndex: index++,
      startTime: fromMin(cursor),
      endTime: fromMin(next),
      capacity: tpl.capacity,
      bookedCount: 0
    })
    cursor = next
  }
  const sch = {
    id: ++db.seq.schedule,
    doctorId: tpl.doctorId,
    departmentId: tpl.departmentId,
    workDate,
    period: tpl.period,
    status,
    slots
  }
  db.schedules.push(sch)
  return sch
}

function bookAt(db, doctorId, workDate, period, start, visitorId, options) {
  const found = findByTime(db, doctorId, workDate, period, start)
  const person = db.visitors.find((item) => item.id === visitorId)
  if (!found || !person || found.slot.bookedCount >= found.slot.capacity) return null
  return place(db, found.sch, found.slot, person, options)
}

function place(db, sch, slot, person, options) {
  const doctor = db.doctors.find((item) => item.id === sch.doctorId)
  const doctorUser = db.users.find((item) => item.id === doctor.userId)
  const deptItem = db.departments.find((item) => item.id === sch.departmentId)
  const chronic = !!person.chronicFlag
  const ap = {
    id: ++db.seq.appointment,
    appointmentNo: `GH${sch.workDate.replace(/-/g, '')}${String(db.seq.appointment).padStart(5, '0')}`,
    userId: person.userId,
    visitorId: person.id,
    visitorName: person.name,
    visitorSex: person.sex,
    visitorAge: person.age,
    chronicFlag: chronic,
    chronicTags: chronic ? [...(person.chronicTags || [])] : [],
    chronicRevisit: chronic,
    departmentId: deptItem.id,
    departmentName: deptItem.name,
    location: deptItem.location,
    doctorId: doctor.id,
    doctorName: doctorUser.realName,
    doctorTitle: doctor.title,
    workDate: sch.workDate,
    period: sch.period,
    periodLabel: sch.period === 'AM' ? '上午' : '下午',
    visitTime: slot.startTime,
    visitEndTime: slot.endTime,
    queueNo: options.queueNo ?? null,
    slotId: slot.id,
    scheduleId: sch.id,
    status: options.status,
    regFee: deptItem.regFee,
    payStatus: options.payStatus,
    holdExpireAt: options.holdExpireAt || null,
    symptomText: options.symptom || '',
    urgency: options.urgency || 'NORMAL',
    diagnosis: options.diagnosis ?? null,
    followUpDate: options.followUpDate ?? null,
    passed: false,
    cancelReason: options.cancelReason ?? null,
    checkInAt: options.checkInAt ?? null,
    calledAt: null,
    finishedAt: options.finishedAt ?? null,
    createdAt: options.createdAt || nowDateTime()
  }
  slot.bookedCount += 1
  db.appointments.push(ap)
  db.payments.push({ id: ++db.seq.payment, appointmentId: ap.id, amount: deptItem.regFee, status: options.payStatus })
  if (options.status === 'NO_SHOW') pushNoShow(db, ap, options.cancelReason || '超时未签到')
  return ap
}

function pushNoShow(db, ap, reason) {
  db.noshows.push({
    id: ++db.seq.noshow,
    appointmentId: ap.id,
    appointmentNo: ap.appointmentNo,
    visitorId: ap.visitorId,
    visitorName: ap.visitorName,
    doctorId: ap.doctorId,
    doctorName: ap.doctorName,
    departmentId: ap.departmentId,
    departmentName: ap.departmentName,
    workDate: ap.workDate,
    reason,
    recordedAt: nowDateTime()
  })
}

function findSlot(db, slotId) {
  for (const sch of db.schedules) {
    const slot = sch.slots.find((item) => item.id === slotId)
    if (slot) return { sch, slot }
  }
  return null
}

function findByTime(db, doctorId, workDate, period, start) {
  const sch = db.schedules.find((item) => item.doctorId === doctorId && item.workDate === workDate && item.period === period)
  if (!sch) return null
  const slot = sch.slots.find((item) => item.startTime === start)
  return slot ? { sch, slot } : null
}

function nextQueue(db, doctorId, workDate, period) {
  const excluded = new Set(['CANCELLED', 'UNPAID', 'NO_SHOW'])
  return db.appointments
    .filter((item) => item.doctorId === doctorId && item.workDate === workDate && item.period === period && !excluded.has(item.status))
    .reduce((max, item) => Math.max(max, item.queueNo || 0), 0) + 1
}

function callOrder(a, b) {
  const period = (a.period === 'AM' ? 0 : 1) - (b.period === 'AM' ? 0 : 1)
  if (period) return period
  if (!!a.passed !== !!b.passed) return a.passed ? 1 : -1
  return (a.queueNo || 999999) - (b.queueNo || 999999) || a.id - b.id
}

function expired(sch, slot) {
  return `${sch.workDate}T${slot.endTime}` <= nowDateTime()
}

function countNoShow(db, visitorId) {
  const from = addDays(todayStr(), -NOSHOW_WINDOW)
  return db.noshows.filter((item) => item.visitorId === visitorId && item.workDate >= from).length
}

function userNoShow(db, userId) {
  const ids = db.visitors.filter((item) => item.userId === userId).map((item) => item.id)
  const from = addDays(todayStr(), -NOSHOW_WINDOW)
  return db.noshows.filter((item) => ids.includes(item.visitorId) && item.workDate >= from).length
}

function queueMeta(db, ap) {
  const peers = db.appointments.filter((item) => item.doctorId === ap.doctorId && item.workDate === ap.workDate && item.period === ap.period)
  const current = peers.find((item) => item.status === 'IN_VISIT')
  const currentQueueNo = current ? current.queueNo : null
  const currentVisitorName = current ? current.visitorName : null
  const show = ap.status === 'CHECKED_IN' || ap.status === 'IN_VISIT'
  if (ap.status !== 'CHECKED_IN' || ap.queueNo == null) {
    return {
      aheadCount: null,
      currentQueueNo: show ? currentQueueNo : null,
      currentVisitorName: show ? currentVisitorName : null
    }
  }
  let ahead = current ? 1 : 0
  peers.forEach((other) => {
    if (other.id === ap.id || other.status !== 'CHECKED_IN') return
    const otherNo = other.queueNo == null ? 999999 : other.queueNo
    if (!ap.passed) {
      if (!other.passed && otherNo < ap.queueNo) ahead += 1
    } else if (!other.passed || otherNo < ap.queueNo) {
      ahead += 1
    }
  })
  return { aheadCount: ahead, currentQueueNo, currentVisitorName }
}

function toAppointment(db, ap) {
  const meta = queueMeta(db, ap)
  return {
    id: ap.id,
    appointmentNo: ap.appointmentNo,
    visitorId: ap.visitorId,
    visitorName: ap.visitorName,
    visitorSex: ap.visitorSex,
    visitorAge: ap.visitorAge,
    chronicFlag: ap.chronicFlag,
    chronicTags: ap.chronicTags || [],
    chronicRevisit: ap.chronicRevisit,
    departmentId: ap.departmentId,
    departmentName: ap.departmentName,
    location: ap.location,
    doctorId: ap.doctorId,
    doctorName: ap.doctorName,
    doctorTitle: ap.doctorTitle,
    workDate: ap.workDate,
    period: ap.period,
    periodLabel: ap.periodLabel,
    visitTime: ap.visitTime,
    visitEndTime: ap.visitEndTime,
    queueNo: ap.queueNo,
    status: ap.status,
    statusLabel: STATUS_LABEL[ap.status] || ap.status,
    regFee: ap.regFee,
    payStatus: ap.payStatus,
    payStatusLabel: PAY_LABEL[ap.payStatus] || ap.payStatus,
    holdExpireAt: ap.holdExpireAt,
    symptomText: ap.symptomText,
    urgency: ap.urgency,
    urgencyLabel: URGENCY_LABEL[ap.urgency] || '一般',
    diagnosis: ap.diagnosis,
    followUpDate: ap.followUpDate,
    passed: ap.passed,
    cancelReason: ap.cancelReason,
    checkInAt: ap.checkInAt,
    calledAt: ap.calledAt,
    finishedAt: ap.finishedAt,
    createdAt: ap.createdAt,
    aheadCount: meta.aheadCount,
    currentQueueNo: meta.currentQueueNo
  }
}

function toMessage(msg) {
  return {
    id: msg.id,
    type: msg.type,
    typeLabel: msg.typeLabel || TYPE_LABEL[msg.type] || msg.type,
    title: msg.title,
    content: msg.content,
    status: msg.status,
    readFlag: msg.readFlag,
    planTime: msg.planTime,
    sentTime: msg.sentTime,
    appointmentId: msg.appointmentId
  }
}

function toVisitor(db, item) {
  return {
    id: item.id,
    name: item.name,
    relationship: item.relationship,
    sex: item.sex,
    age: item.age,
    phone: item.phone,
    idCard: item.idCard,
    chronicFlag: !!item.chronicFlag,
    chronicTags: item.chronicTags || [],
    chronicNote: item.chronicNote || '',
    noShowCount: countNoShow(db, item.id)
  }
}

function toDoctor(db, item) {
  const user = db.users.find((row) => row.id === item.userId)
  const deptItem = db.departments.find((row) => row.id === item.departmentId)
  return {
    id: item.id,
    userId: item.userId,
    username: user?.username || '',
    realName: user?.realName || '',
    phone: user?.phone || '',
    departmentId: item.departmentId,
    departmentName: deptItem?.name || '',
    title: item.title,
    specialty: item.specialty,
    introduction: item.introduction,
    enabled: item.enabled
  }
}

function toDept(db, item) {
  return {
    ...item,
    doctorCount: db.doctors.filter((doctor) => doctor.departmentId === item.id && doctor.enabled).length
  }
}

function toSchedule(db, sch) {
  const doctor = db.doctors.find((item) => item.id === sch.doctorId)
  const user = db.users.find((item) => item.id === doctor?.userId)
  const deptItem = db.departments.find((item) => item.id === sch.departmentId)
  return {
    id: sch.id,
    doctorId: sch.doctorId,
    doctorName: user?.realName || '',
    title: doctor?.title || '',
    departmentId: sch.departmentId,
    departmentName: deptItem?.name || '',
    location: deptItem?.location || '',
    workDate: sch.workDate,
    period: sch.period,
    periodLabel: sch.period === 'AM' ? '上午' : '下午',
    status: sch.status,
    slots: sch.slots.map((slot) => ({
      id: slot.id,
      slotIndex: slot.slotIndex,
      startTime: slot.startTime,
      endTime: slot.endTime,
      capacity: slot.capacity,
      bookedCount: slot.bookedCount,
      remaining: Math.max(0, slot.capacity - slot.bookedCount),
      expired: expired(sch, slot)
    }))
  }
}

function toTemplate(db, tpl) {
  const doctor = db.doctors.find((item) => item.id === tpl.doctorId)
  const user = db.users.find((item) => item.id === doctor?.userId)
  const deptItem = db.departments.find((item) => item.id === tpl.departmentId)
  return {
    id: tpl.id,
    doctorId: tpl.doctorId,
    doctorName: user?.realName || '',
    departmentId: tpl.departmentId,
    departmentName: deptItem?.name || '',
    weekday: tpl.weekday,
    weekdayLabel: weekdayLabel(tpl.weekday),
    period: tpl.period,
    periodLabel: tpl.period === 'AM' ? '上午' : '下午',
    startTime: tpl.startTime,
    endTime: tpl.endTime,
    slotMinutes: tpl.slotMinutes,
    capacity: tpl.capacity,
    enabled: tpl.enabled
  }
}

function toProfile(user) {
  return {
    userId: user.id,
    username: user.username,
    realName: user.realName,
    role: user.role,
    phone: user.phone,
    email: user.email,
    sex: user.sex,
    age: user.age,
    idCard: user.idCard,
    status: user.status
  }
}

function addMessage(db, fields, emitNow = false) {
  const now = nowDateTime()
  const status = fields.status || 'SENT'
  const msg = {
    id: ++db.seq.message,
    userId: fields.userId,
    type: fields.type,
    typeLabel: TYPE_LABEL[fields.type] || fields.type,
    title: fields.title,
    content: fields.content,
    status,
    readFlag: !!fields.readFlag,
    planTime: fields.planTime || now,
    sentTime: status === 'SENT' ? (fields.sentTime || now) : null,
    appointmentId: fields.appointmentId ?? null
  }
  db.messages.unshift(msg)
  if (emitNow && status === 'SENT') {
    emit({ event: 'message', audience: [msg.userId], data: toMessage(msg) })
  }
  return msg
}

function emitQueue(db, doctorId, workDate) {
  const audience = new Set()
  const doctor = db.doctors.find((item) => item.id === doctorId)
  if (doctor) audience.add(doctor.userId)
  db.appointments.forEach((item) => {
    if (item.doctorId === doctorId && item.workDate === workDate) audience.add(item.userId)
  })
  emit({ event: 'queue', audience: [...audience], data: { doctorId, workDate } })
}

function cancelPending(db, appointmentId) {
  db.messages.forEach((msg) => {
    if (msg.appointmentId === appointmentId && msg.status === 'PENDING') msg.status = 'CANCELLED'
  })
}

function setPay(db, ap, status) {
  ap.payStatus = status
  const pay = db.payments.find((item) => item.appointmentId === ap.id)
  if (pay) pay.status = status
}

function release(db, ap) {
  const found = findSlot(db, ap.slotId)
  if (found && found.slot.bookedCount > 0) found.slot.bookedCount -= 1
}

function timeoutClose(db, ap) {
  release(db, ap)
  ap.status = 'CANCELLED'
  ap.cancelReason = '超时未支付'
  ap.holdExpireAt = null
  setPay(db, ap, 'CLOSED')
  cancelPending(db, ap.id)
  addMessage(db, {
    userId: ap.userId,
    type: 'PAY_TIMEOUT',
    title: '支付超时',
    content: `挂号 ${ap.appointmentNo} 超时未支付，已自动取消并释放号源。`,
    appointmentId: ap.id
  }, true)
}

function markNoShow(db, ap, reason, emitNow) {
  ap.status = 'NO_SHOW'
  ap.cancelReason = reason
  pushNoShow(db, ap, reason)
  cancelPending(db, ap.id)
  if (emitNow) {
    addMessage(db, {
      userId: ap.userId,
      type: 'NO_SHOW',
      title: '记为爽约',
      content: `${ap.visitorName} 的 ${ap.workDate} ${hm(ap.visitTime)} 号已记爽约。近 ${NOSHOW_WINDOW} 天累计达到 ${NOSHOW_LIMIT} 次将不能再预约。`,
      appointmentId: ap.id
    }, true)
    emitQueue(db, ap.doctorId, ap.workDate)
  }
}

function scheduleReminders(db, ap) {
  const now = nowDateTime()
  const plans = [
    ['DAY_BEFORE', addMinutes(`${ap.workDate}T${ap.visitTime}`, -24 * 60)],
    ['HOUR_BEFORE', addMinutes(`${ap.workDate}T${ap.visitTime}`, -2 * 60)]
  ]
  plans.forEach(([type, planTime]) => {
    if (planTime <= now) return
    addMessage(db, {
      userId: ap.userId,
      type,
      title: '就诊前提醒',
      content: `${ap.visitorName} 预约了 ${ap.workDate} ${ap.periodLabel} ${hm(ap.visitTime)} ${ap.departmentName} ${ap.doctorName}，请按时就诊。`,
      appointmentId: ap.id,
      status: 'PENDING',
      planTime
    })
  })
}

function sweep(db) {
  const now = nowDateTime()
  db.appointments.forEach((ap) => {
    if (ap.status === 'UNPAID' && ap.holdExpireAt && ap.holdExpireAt <= now) timeoutClose(db, ap)
    if (ap.status === 'BOOKED') {
      const deadline = addMinutes(`${ap.workDate}T${ap.visitEndTime}`, 30)
      if (deadline <= now) markNoShow(db, ap, '超过就诊时段仍未签到', true)
    }
  })
  db.messages.forEach((msg) => {
    if (msg.status === 'PENDING' && msg.planTime && msg.planTime <= now) {
      msg.status = 'SENT'
      msg.sentTime = now
      emit({ event: 'message', audience: [msg.userId], data: toMessage(msg) })
    }
  })
}

function runTriage(db, symptomText, tags, age, sex) {
  const text = `${symptomText || ''} ${(tags || []).join(' ')}`
  const rank = { NORMAL: 1, PRIORITY: 2, EMERGENCY: 3 }
  let urgency = 'NORMAL'
  let redFlag = false
  let advice = '可预约社区门诊对应科室。'
  const hits = []
  const bucket = new Map()
  db.rules.filter((rule) => rule.enabled).forEach((rule) => {
    if (!rule.keyword || !text.includes(rule.keyword)) return
    if (rule.minAge != null && (age == null || age < rule.minAge)) return
    if (rule.maxAge != null && (age == null || age > rule.maxAge)) return
    if (rule.sex && rule.sex !== sex) return
    hits.push(rule.keyword)
    if ((rank[rule.urgency] || 0) > rank[urgency]) urgency = rule.urgency
    if (rule.redFlag) {
      redFlag = true
      if (rule.advice) advice = rule.advice
    }
    const deptItem = db.departments.find((item) => item.id === rule.departmentId)
    if (!deptItem) return
    const prev = bucket.get(deptItem.id)
    if (!prev || rule.weight > prev.score) {
      bucket.set(deptItem.id, {
        departmentId: deptItem.id,
        departmentName: deptItem.name,
        location: deptItem.location,
        regFee: deptItem.regFee,
        score: rule.weight,
        confidence: Math.max(1, Math.min(99, Math.round(rule.weight * 0.96))),
        reason: `匹配症状：${rule.keyword}`
      })
    }
  })
  if (redFlag && !advice.includes('急症')) advice = '急症建议立即就医。'
  return {
    urgency,
    urgencyLabel: URGENCY_LABEL[urgency],
    redFlag,
    advice,
    hits: [...new Set(hits)],
    recommendations: [...bucket.values()].sort((a, b) => b.score - a.score)
  }
}

function gate(ctx, role) {
  if (!ctx.user) return fail(401, '未登录或登录已过期')
  if (role && ctx.user.role !== role) return fail(403, '没有权限')
  return null
}

function requireDoctor(ctx) {
  const err = gate(ctx, 'DOCTOR')
  if (err) return { err }
  const doctor = ctx.db.doctors.find((item) => item.userId === ctx.user.userId && item.enabled)
  if (!doctor) return { err: fail(403, '医生账号不可用') }
  return { doctor }
}

function ownAppt(ctx, id) {
  return ctx.db.appointments.find((item) => item.id === id && item.userId === ctx.user.userId)
}

function doctorToday(db, doctor, date) {
  const items = db.appointments
    .filter((item) => item.doctorId === doctor.id && item.workDate === date)
    .sort((a, b) => {
      const period = (a.period === 'AM' ? 0 : 1) - (b.period === 'AM' ? 0 : 1)
      if (period) return period
      const missing = (a.queueNo == null ? 1 : 0) - (b.queueNo == null ? 1 : 0)
      if (missing) return missing
      return (a.queueNo || 0) - (b.queueNo || 0) || String(a.visitTime).localeCompare(String(b.visitTime)) || a.id - b.id
    })
    .map((item) => toAppointment(db, item))
  const user = db.users.find((item) => item.id === doctor.userId)
  const deptItem = db.departments.find((item) => item.id === doctor.departmentId)
  return {
    date,
    doctorId: doctor.id,
    doctorName: user?.realName || '',
    departmentName: deptItem?.name || '',
    waitingCount: items.filter((item) => item.status === 'CHECKED_IN').length,
    inVisit: items.find((item) => item.status === 'IN_VISIT') || null,
    completedCount: items.filter((item) => item.status === 'COMPLETED').length,
    bookedCount: items.filter((item) => item.status === 'BOOKED').length,
    noShowCount: items.filter((item) => item.status === 'NO_SHOW').length,
    items
  }
}

function forwardRange(from, to) {
  const today = todayStr()
  const end = to || addDays(from || today, 13)
  const start = from || addDays(end, -13)
  if (start > end) return null
  return { from: start, to: end }
}

function listSchedules(db, { from, to, departmentId, doctorId, publishedOnly }) {
  const range = forwardRange(from, to)
  if (!range) return []
  return db.schedules
    .filter((item) => {
      if (publishedOnly && item.status !== 'PUBLISHED') return false
      if (item.workDate < range.from || item.workDate > range.to) return false
      if (departmentId && item.departmentId !== departmentId) return false
      if (doctorId && item.doctorId !== doctorId) return false
      return true
    })
    .sort((a, b) => a.workDate.localeCompare(b.workDate) || (a.period === b.period ? a.doctorId - b.doctorId : a.period === 'AM' ? -1 : 1))
    .map((item) => toSchedule(db, item))
}

function applyVisitor(item, body) {
  const name = String(body.name || '').trim()
  const relations = ['本人', '父母', '子女', '配偶', '其他']
  if (!name) return '请填写姓名'
  if (!relations.includes(body.relationship)) return '请选择与账号的关系'
  item.name = name
  item.relationship = body.relationship
  item.sex = body.sex || ''
  item.age = body.age == null || body.age === '' ? null : Number(body.age)
  item.phone = body.phone || ''
  item.idCard = body.idCard || null
  item.chronicFlag = !!body.chronicFlag
  item.chronicTags = item.chronicFlag ? [...(body.chronicTags || [])].filter(Boolean) : []
  item.chronicNote = body.chronicNote || ''
  return ''
}

function normalize(url) {
  let path = String(url || '').split('?')[0]
  if (path.startsWith('/api/')) path = path.slice(4)
  if (!path.startsWith('/')) path = `/${path}`
  if (path.length > 1 && path.endsWith('/')) path = path.slice(0, -1)
  return path
}

function readQuery(config) {
  const query = { ...(config.params || {}) }
  const raw = String(config.url || '')
  const index = raw.indexOf('?')
  if (index >= 0) new URLSearchParams(raw.slice(index + 1)).forEach((value, key) => { query[key] = value })
  return query
}

function readBody(config) {
  let data = config.data
  if (typeof data === 'string' && data) {
    try { data = JSON.parse(data) } catch { return {} }
  }
  return data && typeof data === 'object' ? data : {}
}

function bearer(config) {
  const headers = config.headers || {}
  const value = typeof headers.get === 'function'
    ? (headers.get('Authorization') || headers.get('authorization') || '')
    : (headers.Authorization || headers.authorization || '')
  const text = String(value || '')
  return text.startsWith('Bearer ') ? text.slice(7).trim() : ''
}

function login(ctx) {
  const user = ctx.db.users.find((item) => item.username === ctx.body.username)
  if (!user || user.password !== ctx.body.password) return fail(400, '用户名或密码错误')
  if (user.status !== 'ACTIVE') return fail(400, '账号已停用')
  return ok(sessionOf(user))
}

function register(ctx) {
  const username = String(ctx.body.username || '')
  const password = String(ctx.body.password || '')
  const realName = String(ctx.body.realName || '').trim()
  if (!/^[A-Za-z0-9_]{4,20}$/.test(username)) return fail(400, '用户名长度为 4 到 20 位，只能包含字母、数字和下划线')
  if (password.length < 6 || password.length > 32) return fail(400, '密码长度为 6 到 32 位')
  if (!realName) return fail(400, '请输入姓名')
  if (ctx.db.users.some((item) => item.username === username)) return fail(400, '用户名已存在')
  const user = {
    id: ++ctx.db.seq.user,
    username,
    password,
    role: 'PATIENT',
    realName,
    phone: ctx.body.phone || '',
    email: null,
    sex: ctx.body.sex || null,
    age: ctx.body.age == null ? null : Number(ctx.body.age),
    idCard: null,
    status: 'ACTIVE'
  }
  ctx.db.users.push(user)
  ctx.db.visitors.push({
    id: ++ctx.db.seq.visitor,
    userId: user.id,
    name: realName,
    relationship: '本人',
    sex: user.sex || '',
    age: user.age,
    phone: user.phone,
    idCard: null,
    chronicFlag: false,
    chronicTags: [],
    chronicNote: ''
  })
  return ok(sessionOf(user))
}

function me(ctx) {
  const err = gate(ctx)
  if (err) return err
  const user = ctx.db.users.find((item) => item.id === ctx.user.userId)
  return ok(toProfile(user))
}

function updateProfile(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  const user = ctx.db.users.find((item) => item.id === ctx.user.userId)
  if (ctx.body.realName) user.realName = String(ctx.body.realName).trim()
  user.phone = ctx.body.phone ?? user.phone
  user.email = ctx.body.email || null
  user.sex = ctx.body.sex || user.sex
  if (ctx.body.age != null && ctx.body.age !== '') user.age = Number(ctx.body.age)
  user.idCard = ctx.body.idCard || null
  const self = ctx.db.visitors.find((item) => item.userId === user.id && item.relationship === '本人')
  if (self) {
    self.name = user.realName
    self.phone = user.phone
    self.sex = user.sex
    self.age = user.age
  }
  return ok(toProfile(user))
}

function catalogDepartments(ctx) {
  const err = gate(ctx)
  if (err) return err
  return ok(ctx.db.departments.filter((item) => item.enabled).sort((a, b) => a.sortOrder - b.sortOrder).map((item) => toDept(ctx.db, item)))
}

function catalogDoctors(ctx) {
  const err = gate(ctx)
  if (err) return err
  const departmentId = ctx.params[0]
  const list = ctx.db.doctors.filter((item) => item.departmentId === departmentId && item.enabled)
  return ok(list.map((item) => toDoctor(ctx.db, item)))
}

function catalogDoctor(ctx) {
  const err = gate(ctx)
  if (err) return err
  const doctor = ctx.db.doctors.find((item) => item.id === ctx.params[0] && item.enabled)
  if (!doctor) return fail(400, '医生不存在')
  return ok(toDoctor(ctx.db, doctor))
}

function catalogDoctorSchedules(ctx) {
  const err = gate(ctx)
  if (err) return err
  return ok(listSchedules(ctx.db, {
    from: ctx.query.from,
    to: ctx.query.to,
    doctorId: ctx.params[0],
    publishedOnly: true
  }))
}

function catalogDeptSchedules(ctx) {
  const err = gate(ctx)
  if (err) return err
  return ok(listSchedules(ctx.db, {
    from: ctx.query.from,
    to: ctx.query.to,
    departmentId: ctx.params[0],
    publishedOnly: true
  }))
}

function visitors(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  return ok(ctx.db.visitors.filter((item) => item.userId === ctx.user.userId).map((item) => toVisitor(ctx.db, item)))
}

function createVisitor(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  const item = {
    id: ++ctx.db.seq.visitor,
    userId: ctx.user.userId,
    name: '',
    relationship: '',
    sex: '',
    age: null,
    phone: '',
    idCard: null,
    chronicFlag: false,
    chronicTags: [],
    chronicNote: ''
  }
  const message = applyVisitor(item, ctx.body)
  if (message) return fail(400, message)
  ctx.db.visitors.push(item)
  return ok(toVisitor(ctx.db, item))
}

function updateVisitor(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  const item = ctx.db.visitors.find((row) => row.id === ctx.params[0] && row.userId === ctx.user.userId)
  if (!item) return fail(400, '就诊人不存在')
  const message = applyVisitor(item, ctx.body)
  if (message) return fail(400, message)
  return ok(toVisitor(ctx.db, item))
}

function deleteVisitor(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  const item = ctx.db.visitors.find((row) => row.id === ctx.params[0] && row.userId === ctx.user.userId)
  if (!item) return fail(400, '就诊人不存在')
  const selves = ctx.db.visitors.filter((row) => row.userId === ctx.user.userId && row.relationship === '本人')
  if (item.relationship === '本人' && selves.length <= 1) return fail(400, '不能删除当前唯一的「本人」就诊人')
  if (ctx.db.appointments.some((row) => row.visitorId === item.id && ACTIVE.includes(row.status))) {
    return fail(400, '该就诊人仍有未完成的挂号')
  }
  ctx.db.visitors = ctx.db.visitors.filter((row) => row.id !== item.id)
  return ok(null)
}

function triage(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  return ok(runTriage(ctx.db, ctx.body.symptomText, ctx.body.tags, ctx.body.age, ctx.body.sex))
}

function createAppointment(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  const found = findSlot(ctx.db, Number(ctx.body.slotId))
  if (!found) return fail(400, '号源不存在')
  const { sch, slot } = found
  if (sch.status !== 'PUBLISHED') return fail(400, '排班未发布')
  if (expired(sch, slot)) return fail(400, '该时段已过期')
  const doctor = ctx.db.doctors.find((item) => item.id === sch.doctorId)
  if (!doctor?.enabled) return fail(400, '该医生已停诊')
  if (slot.bookedCount >= slot.capacity) return fail(400, '号源已满')
  const person = ctx.db.visitors.find((item) => item.id === Number(ctx.body.visitorId) && item.userId === ctx.user.userId)
  if (!person) return fail(400, '就诊人不存在')
  if (countNoShow(ctx.db, person.id) >= NOSHOW_LIMIT) {
    return fail(400, `该就诊人在近${NOSHOW_WINDOW}天内爽约已达${NOSHOW_LIMIT}次，暂不能预约`)
  }
  const count = ctx.db.appointments.filter((item) => item.userId === ctx.user.userId && item.workDate === sch.workDate && ACTIVE.includes(item.status)).length
  if (count >= MAX_PER_DAY) return fail(400, `同一天有效挂号不能超过${MAX_PER_DAY}个`)
  if (ctx.db.appointments.some((item) => item.visitorId === person.id && item.slotId === slot.id && item.status !== 'CANCELLED')) {
    return fail(400, '该就诊人已预约此时段')
  }
  const judged = runTriage(ctx.db, ctx.body.symptomText, ctx.body.tags, person.age, person.sex)
  const ap = place(ctx.db, sch, slot, person, {
    status: 'UNPAID',
    payStatus: 'UNPAID',
    holdExpireAt: addMinutes(nowDateTime(), HOLD_MINUTES),
    symptom: ctx.body.symptomText || '',
    urgency: judged.urgency
  })
  return ok(toAppointment(ctx.db, ap))
}

function patientAppointments(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  const status = ctx.query.status
  return ok(ctx.db.appointments
    .filter((item) => item.userId === ctx.user.userId && (!status || item.status === status))
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id)
    .map((item) => toAppointment(ctx.db, item)))
}

function patientAppointment(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  const ap = ownAppt(ctx, ctx.params[0])
  if (!ap) return fail(400, '挂号不存在')
  return ok(toAppointment(ctx.db, ap))
}

function pay(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  const ap = ownAppt(ctx, ctx.params[0])
  if (!ap) return fail(400, '挂号不存在')
  if (ap.status === 'CANCELLED' && ap.cancelReason === '超时未支付') return fail(400, '订单已超时，号源已释放')
  if (ap.status !== 'UNPAID') {
    if (ap.payStatus === 'PAID') return ok(toAppointment(ctx.db, ap))
    return deny(ap.status, 'BOOKED')
  }
  ap.status = 'BOOKED'
  ap.holdExpireAt = null
  setPay(ctx.db, ap, 'PAID')
  addMessage(ctx.db, {
    userId: ap.userId,
    type: 'BOOKED',
    title: '预约成功',
    content: `您已成功预约 ${ap.workDate} ${ap.periodLabel} ${hm(ap.visitTime)} ${ap.departmentName} ${ap.doctorName} 的号，请按时就诊。`,
    appointmentId: ap.id
  }, true)
  scheduleReminders(ctx.db, ap)
  emitQueue(ctx.db, ap.doctorId, ap.workDate)
  return ok(toAppointment(ctx.db, ap))
}

function cancelAppt(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  const ap = ownAppt(ctx, ctx.params[0])
  if (!ap) return fail(400, '挂号不存在')
  if (!['UNPAID', 'BOOKED'].includes(ap.status)) return deny(ap.status, 'CANCELLED')
  const paid = ap.payStatus === 'PAID'
  release(ctx.db, ap)
  ap.status = 'CANCELLED'
  ap.cancelReason = String(ctx.body.reason || '').trim() || '用户取消'
  ap.holdExpireAt = null
  setPay(ctx.db, ap, paid ? 'REFUNDED' : 'CLOSED')
  cancelPending(ctx.db, ap.id)
  addMessage(ctx.db, {
    userId: ap.userId,
    type: paid ? 'REFUND' : 'CANCELLED',
    title: paid ? '预约已取消并退款' : '预约已取消',
    content: `${ap.appointmentNo} 已取消${paid ? '，费用将原路退回' : '，号源已释放'}。${ap.cancelReason ? `原因：${ap.cancelReason}` : ''}`,
    appointmentId: ap.id
  }, true)
  emitQueue(ctx.db, ap.doctorId, ap.workDate)
  return ok(toAppointment(ctx.db, ap))
}

function reschedule(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  const ap = ownAppt(ctx, ctx.params[0])
  if (!ap) return fail(400, '挂号不存在')
  if (ap.status !== 'UNPAID' && ap.status !== 'BOOKED') return fail(400, '仅待支付或已预约可以改约')
  const slotId = Number(ctx.body?.slotId)
  if (!slotId) return fail(400, '请选择号源')
  if (ap.slotId === slotId) return ok(toAppointment(ctx.db, ap))
  const found = findSlot(ctx.db, slotId)
  if (!found) return fail(400, '号源不存在')
  const { sch, slot } = found
  if (sch.status !== 'PUBLISHED') return fail(400, '排班未发布')
  if (expired(sch, slot)) return fail(400, '该时段已过期')
  const doctor = ctx.db.doctors.find((item) => item.id === sch.doctorId)
  if (!doctor?.enabled) return fail(400, '该医生已停诊')
  const dept = ctx.db.departments.find((item) => item.id === sch.departmentId)
  if (!dept?.enabled) return fail(400, '该科室已停用')
  if (sch.workDate !== ap.workDate) {
    const count = ctx.db.appointments.filter((item) => item.userId === ap.userId && item.workDate === sch.workDate && ACTIVE.includes(item.status)).length
    if (count >= MAX_PER_DAY) return fail(400, `同一天有效挂号不能超过${MAX_PER_DAY}个`)
  }
  if (countNoShow(ctx.db, ap.visitorId) >= NOSHOW_LIMIT) {
    return fail(400, `该就诊人在近${NOSHOW_WINDOW}天内爽约已达${NOSHOW_LIMIT}次，暂不能预约`)
  }
  if (ctx.db.appointments.some((item) => item.id !== ap.id && item.visitorId === ap.visitorId && item.slotId === slot.id && item.status !== 'CANCELLED')) {
    return fail(400, '该就诊人已预约此时段')
  }
  if (slot.bookedCount >= slot.capacity) return fail(400, '号源已满')
  release(ctx.db, ap)
  slot.bookedCount += 1
  const doctorUser = ctx.db.users.find((item) => item.id === doctor.userId)
  ap.slotId = slot.id
  ap.scheduleId = sch.id
  ap.departmentId = dept.id
  ap.departmentName = dept.name
  ap.location = dept.location
  ap.doctorId = doctor.id
  ap.doctorName = doctorUser?.realName || ''
  ap.doctorTitle = doctor.title
  ap.workDate = sch.workDate
  ap.period = sch.period
  ap.periodLabel = sch.period === 'AM' ? '上午' : '下午'
  ap.visitTime = slot.startTime
  ap.visitEndTime = slot.endTime
  if (ap.status === 'UNPAID') {
    ap.regFee = dept.regFee
    ap.holdExpireAt = addMinutes(nowDateTime(), HOLD_MINUTES)
    const pay = ctx.db.payments.find((item) => item.appointmentId === ap.id)
    if (pay) pay.amount = ap.regFee
  }
  cancelPending(ctx.db, ap.id)
  if (ap.status === 'BOOKED') scheduleReminders(ctx.db, ap)
  emitQueue(ctx.db, ap.doctorId, ap.workDate)
  return ok(toAppointment(ctx.db, ap))
}

function checkIn(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  const ap = ownAppt(ctx, ctx.params[0])
  if (!ap) return fail(400, '挂号不存在')
  if (ap.workDate !== todayStr()) return fail(400, '仅能在就诊当天签到')
  if (ap.status !== 'BOOKED') return deny(ap.status, 'CHECKED_IN')
  ap.status = 'CHECKED_IN'
  ap.queueNo = nextQueue(ctx.db, ap.doctorId, ap.workDate, ap.period)
  ap.checkInAt = nowDateTime()
  ap.passed = false
  addMessage(ctx.db, {
    userId: ap.userId,
    type: 'CHECK_IN',
    title: '签到成功',
    content: `签到成功，您的排队号是 ${ap.queueNo}。`,
    appointmentId: ap.id
  }, true)
  emitQueue(ctx.db, ap.doctorId, ap.workDate)
  return ok(toAppointment(ctx.db, ap))
}

function queueOf(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  const ap = ownAppt(ctx, ctx.params[0])
  if (!ap) return fail(400, '挂号不存在')
  const meta = queueMeta(ctx.db, ap)
  return ok({
    appointmentId: ap.id,
    status: ap.status,
    statusLabel: STATUS_LABEL[ap.status],
    queueNo: ap.queueNo,
    aheadCount: meta.aheadCount,
    currentVisitorName: meta.currentVisitorName,
    currentQueueNo: meta.currentQueueNo,
    doctorName: ap.doctorName,
    departmentName: ap.departmentName,
    location: ap.location,
    passed: ap.passed
  })
}

function messages(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  return ok(ctx.db.messages
    .filter((item) => item.userId === ctx.user.userId)
    .sort((a, b) => b.id - a.id)
    .map(toMessage))
}

function readMessage(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  const msg = ctx.db.messages.find((item) => item.id === ctx.params[0] && item.userId === ctx.user.userId)
  if (!msg) return fail(400, '消息不存在')
  if (msg.status === 'SENT') msg.readFlag = true
  return ok(toMessage(msg))
}

function unread(ctx) {
  const err = gate(ctx, 'PATIENT')
  if (err) return err
  const count = ctx.db.messages.filter((item) => item.userId === ctx.user.userId && item.status === 'SENT' && !item.readFlag).length
  return ok({ count })
}

function todayBoard(ctx) {
  const { err, doctor } = requireDoctor(ctx)
  if (err) return err
  return ok(doctorToday(ctx.db, doctor, ctx.query.date || todayStr()))
}

function callNext(ctx) {
  const { err, doctor } = requireDoctor(ctx)
  if (err) return err
  const today = todayStr()
  if (ctx.db.appointments.some((item) => item.doctorId === doctor.id && item.status === 'IN_VISIT')) {
    return fail(400, '请先完成或过号当前患者')
  }
  const waiting = ctx.db.appointments
    .filter((item) => item.doctorId === doctor.id && item.workDate === today && item.status === 'CHECKED_IN')
    .sort(callOrder)
  const next = waiting[0]
  if (!next) return fail(400, '当前没有候诊患者')
  next.status = 'IN_VISIT'
  next.passed = false
  next.calledAt = nowDateTime()
  addMessage(ctx.db, {
    userId: next.userId,
    type: 'QUEUE_CALL',
    title: '叫号提醒',
    content: `请 ${next.visitorName}（${next.queueNo} 号）前往${next.location}就诊。`,
    appointmentId: next.id
  }, true)
  const follow = waiting[1]
  if (follow) {
    addMessage(ctx.db, {
      userId: follow.userId,
      type: 'QUEUE_SOON',
      title: '即将轮到',
      content: `即将轮到您（${follow.queueNo} 号），请到诊室门口等候。`,
      appointmentId: follow.id
    }, true)
  }
  emitQueue(ctx.db, doctor.id, today)
  return ok(toAppointment(ctx.db, next))
}

function recall(ctx) {
  const { err, doctor } = requireDoctor(ctx)
  if (err) return err
  const ap = ctx.db.appointments.find((item) => item.doctorId === doctor.id && item.workDate === todayStr() && item.status === 'IN_VISIT')
  if (!ap) return fail(400, '当前没有就诊中的患者')
  ap.calledAt = nowDateTime()
  addMessage(ctx.db, {
    userId: ap.userId,
    type: 'QUEUE_CALL',
    title: '叫号提醒',
    content: `重呼：请 ${ap.visitorName}（${ap.queueNo} 号）立即到 ${ap.location} 就诊。`,
    appointmentId: ap.id
  }, true)
  return ok(toAppointment(ctx.db, ap))
}

function skip(ctx) {
  const { err, doctor } = requireDoctor(ctx)
  if (err) return err
  const ap = ctx.db.appointments.find((item) => item.doctorId === doctor.id && item.workDate === todayStr() && item.status === 'IN_VISIT')
  if (!ap) return fail(400, '当前没有就诊中的患者')
  ap.status = 'CHECKED_IN'
  ap.passed = true
  addMessage(ctx.db, {
    userId: ap.userId,
    type: 'PASSED',
    title: '已过号',
    content: `${ap.visitorName}（${ap.queueNo} 号）已过号，请联系分诊台或等待医生再次叫号。`,
    appointmentId: ap.id
  }, true)
  emitQueue(ctx.db, doctor.id, ap.workDate)
  return ok(toAppointment(ctx.db, ap))
}

function complete(ctx) {
  const { err, doctor } = requireDoctor(ctx)
  if (err) return err
  const ap = ctx.db.appointments.find((item) => item.id === Number(ctx.body.appointmentId) && item.doctorId === doctor.id)
  if (!ap) return fail(400, '挂号不存在')
  if (ap.status !== 'IN_VISIT') return deny(ap.status, 'COMPLETED')
  const diagnosis = String(ctx.body.diagnosis || '').trim()
  if (!diagnosis) return fail(400, '请填写诊断')
  ap.diagnosis = diagnosis
  ap.status = 'COMPLETED'
  ap.finishedAt = nowDateTime()
  if (ap.chronicFlag) {
    ap.followUpDate = ctx.body.followUpDate || addDays(todayStr(), FOLLOW_UP_DAYS)
    addMessage(ctx.db, {
      userId: ap.userId,
      type: 'FOLLOW_UP',
      title: '复诊提醒',
      content: `${ap.visitorName} 请于 ${ap.followUpDate} 回${ap.departmentName}找 ${ap.doctorName} 复诊。`,
      appointmentId: ap.id,
      status: 'PENDING',
      planTime: `${ap.followUpDate}T08:00:00`
    })
  } else if (ctx.body.followUpDate) {
    ap.followUpDate = ctx.body.followUpDate
  }
  addMessage(ctx.db, {
    userId: ap.userId,
    type: 'COMPLETED',
    title: '就诊完成',
    content: `${ap.visitorName} 的就诊已完成。诊断：${diagnosis}`,
    appointmentId: ap.id
  }, true)
  emitQueue(ctx.db, doctor.id, ap.workDate)
  return ok(toAppointment(ctx.db, ap))
}

function doctorNoShow(ctx) {
  const { err, doctor } = requireDoctor(ctx)
  if (err) return err
  const ap = ctx.db.appointments.find((item) => item.id === Number(ctx.body.appointmentId) && item.doctorId === doctor.id)
  if (!ap) return fail(400, '挂号不存在')
  if (ap.status !== 'BOOKED') return deny(ap.status, 'NO_SHOW')
  markNoShow(ctx.db, ap, '医生标记爽约', true)
  return ok(toAppointment(ctx.db, ap))
}

function doctorSchedules(ctx) {
  const { err, doctor } = requireDoctor(ctx)
  if (err) return err
  return ok(listSchedules(ctx.db, { from: ctx.query.from, to: ctx.query.to, doctorId: doctor.id, publishedOnly: false }))
}

function stats(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const to = ctx.query.to || todayStr()
  const from = ctx.query.from || addDays(to, -6)
  const departmentId = num(ctx.query.departmentId)
  const doctorId = num(ctx.query.doctorId)
  const schedules = ctx.db.schedules.filter((item) => item.workDate >= from && item.workDate <= to
    && (!departmentId || item.departmentId === departmentId)
    && (!doctorId || item.doctorId === doctorId))
  const appointments = ctx.db.appointments.filter((item) => item.workDate >= from && item.workDate <= to
    && (!departmentId || item.departmentId === departmentId)
    && (!doctorId || item.doctorId === doctorId))
  const paid = new Set(['BOOKED', 'CHECKED_IN', 'IN_VISIT', 'COMPLETED', 'NO_SHOW'])
  const pack = (rows, schs) => {
    let slotCapacity = 0
    let slotUsed = 0
    schs.forEach((sch) => sch.slots.forEach((slot) => {
      slotCapacity += slot.capacity
      slotUsed += slot.bookedCount
    }))
    const bookingCount = rows.filter((item) => paid.has(item.status)).length
    const visitCount = rows.filter((item) => item.status === 'COMPLETED').length
    const noShowCount = rows.filter((item) => item.status === 'NO_SHOW').length
    return {
      slotCapacity,
      slotUsed,
      slotUsageRate: slotCapacity ? round1(slotUsed / slotCapacity * 100) : 0,
      visitCount,
      bookingCount,
      noShowCount,
      noShowRate: bookingCount ? round1(noShowCount / bookingCount * 100) : 0
    }
  }
  const summary = pack(appointments, schedules)
  const daily = eachDate(from, to).map((date) => ({
    date,
    ...(() => {
      const part = pack(
        appointments.filter((item) => item.workDate === date),
        schedules.filter((item) => item.workDate === date)
      )
      return {
        bookings: part.bookingCount,
        visits: part.visitCount,
        noShow: part.noShowCount,
        slotCapacity: part.slotCapacity,
        slotUsed: part.slotUsed,
        usageRate: part.slotUsageRate
      }
    })()
  }))
  const deptIds = [...new Set(schedules.map((item) => item.departmentId).concat(appointments.map((item) => item.departmentId)))]
  const byDepartment = deptIds.map((id) => {
    const deptItem = ctx.db.departments.find((item) => item.id === id)
    const part = pack(
      appointments.filter((item) => item.departmentId === id),
      schedules.filter((item) => item.departmentId === id)
    )
    return { id, name: deptItem?.name || '', bookings: part.bookingCount, visits: part.visitCount, noShow: part.noShowCount, slotCapacity: part.slotCapacity, slotUsed: part.slotUsed, usageRate: part.slotUsageRate, noShowRate: part.noShowRate }
  })
  const doctorIds = [...new Set(schedules.map((item) => item.doctorId).concat(appointments.map((item) => item.doctorId)))]
  const byDoctor = doctorIds.map((id) => {
    const doctor = ctx.db.doctors.find((item) => item.id === id)
    const user = ctx.db.users.find((item) => item.id === doctor?.userId)
    const deptItem = ctx.db.departments.find((item) => item.id === doctor?.departmentId)
    const part = pack(
      appointments.filter((item) => item.doctorId === id),
      schedules.filter((item) => item.doctorId === id)
    )
    return {
      id,
      name: user?.realName || '',
      departmentName: deptItem?.name || '',
      bookings: part.bookingCount,
      visits: part.visitCount,
      noShow: part.noShowCount,
      slotCapacity: part.slotCapacity,
      slotUsed: part.slotUsed,
      usageRate: part.slotUsageRate,
      noShowRate: part.noShowRate
    }
  })
  const pieMap = new Map()
  appointments.forEach((item) => {
    const name = STATUS_LABEL[item.status] || item.status
    pieMap.set(name, (pieMap.get(name) || 0) + 1)
  })
  return ok({
    from,
    to,
    ...summary,
    daily,
    byDepartment,
    byDoctor,
    statusPie: [...pieMap.entries()].map(([name, value]) => ({ name, value }))
  })
}

function adminDepartments(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  return ok([...ctx.db.departments].sort((a, b) => a.sortOrder - b.sortOrder).map((item) => toDept(ctx.db, item)))
}

function saveDepartment(ctx, current) {
  const name = String(ctx.body.name || '').trim()
  const code = String(ctx.body.code || '').trim().toUpperCase()
  if (!name || !code) return fail(400, '请填写科室名称和编码')
  if (ctx.db.departments.some((item) => item.code === code && item.id !== current?.id)) return fail(400, '科室编码已存在')
  const target = current || {
    id: ++ctx.db.seq.department,
    name: '',
    code: '',
    description: '',
    location: '',
    regFee: 0,
    sortOrder: ctx.db.departments.length + 1,
    enabled: true
  }
  target.name = name
  target.code = code
  target.description = ctx.body.description || ''
  target.location = ctx.body.location || ''
  target.regFee = Number(ctx.body.regFee || 0)
  target.sortOrder = Number(ctx.body.sortOrder || target.sortOrder || 1)
  target.enabled = ctx.body.enabled !== false
  if (!current) ctx.db.departments.push(target)
  return ok(toDept(ctx.db, target))
}

function createDepartment(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  return saveDepartment(ctx, null)
}

function updateDepartment(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const current = ctx.db.departments.find((item) => item.id === ctx.params[0])
  if (!current) return fail(400, '科室不存在')
  return saveDepartment(ctx, current)
}

function disableDepartment(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const current = ctx.db.departments.find((item) => item.id === ctx.params[0])
  if (!current) return fail(400, '科室不存在')
  current.enabled = false
  return ok(toDept(ctx.db, current))
}

function adminDoctors(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  return ok(ctx.db.doctors.map((item) => toDoctor(ctx.db, item)))
}

function createDoctor(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const username = String(ctx.body.username || '')
  const password = String(ctx.body.password || '')
  const realName = String(ctx.body.realName || '').trim()
  if (!/^[A-Za-z0-9_]{4,20}$/.test(username)) return fail(400, '用户名长度为 4 到 20 位，只能包含字母、数字和下划线')
  if (password.length < 6) return fail(400, '密码至少 6 位')
  if (!realName) return fail(400, '请填写姓名')
  if (ctx.db.users.some((item) => item.username === username)) return fail(400, '用户名已存在')
  const deptItem = ctx.db.departments.find((item) => item.id === Number(ctx.body.departmentId) && item.enabled)
  if (!deptItem) return fail(400, '请选择启用的科室')
  const user = {
    id: ++ctx.db.seq.user,
    username,
    password,
    role: 'DOCTOR',
    realName,
    phone: ctx.body.phone || '',
    email: null,
    sex: null,
    age: null,
    idCard: null,
    status: 'ACTIVE'
  }
  ctx.db.users.push(user)
  const doctor = {
    id: ++ctx.db.seq.doctor,
    userId: user.id,
    departmentId: deptItem.id,
    title: ctx.body.title || '医师',
    specialty: ctx.body.specialty || '',
    introduction: ctx.body.introduction || '',
    enabled: true
  }
  ctx.db.doctors.push(doctor)
  return ok(toDoctor(ctx.db, doctor))
}

function updateDoctor(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const doctor = ctx.db.doctors.find((item) => item.id === ctx.params[0])
  if (!doctor) return fail(400, '医生不存在')
  const user = ctx.db.users.find((item) => item.id === doctor.userId)
  const deptItem = ctx.db.departments.find((item) => item.id === Number(ctx.body.departmentId))
  if (!deptItem) return fail(400, '请选择科室')
  user.realName = String(ctx.body.realName || user.realName).trim()
  user.phone = ctx.body.phone ?? user.phone
  doctor.departmentId = deptItem.id
  doctor.title = ctx.body.title || doctor.title
  doctor.specialty = ctx.body.specialty || ''
  doctor.introduction = ctx.body.introduction || ''
  doctor.enabled = ctx.body.enabled !== false
  ctx.db.templates.forEach((tpl) => {
    if (tpl.doctorId === doctor.id) tpl.departmentId = doctor.departmentId
  })
  return ok(toDoctor(ctx.db, doctor))
}

function disableDoctor(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const doctor = ctx.db.doctors.find((item) => item.id === ctx.params[0])
  if (!doctor) return fail(400, '医生不存在')
  doctor.enabled = false
  return ok(toDoctor(ctx.db, doctor))
}

function adminTemplates(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const doctorId = num(ctx.query.doctorId)
  return ok(ctx.db.templates
    .filter((item) => !doctorId || item.doctorId === doctorId)
    .map((item) => toTemplate(ctx.db, item)))
}

function writeTemplate(ctx, current) {
  const doctorId = Number(ctx.body.doctorId || current?.doctorId)
  const doctor = ctx.db.doctors.find((item) => item.id === doctorId)
  if (!doctor) return fail(400, '请选择医生')
  const weekday = Number(ctx.body.weekday)
  const period = ctx.body.period
  const startTime = hms(ctx.body.startTime)
  const endTime = hms(ctx.body.endTime)
  const slotMinutes = Number(ctx.body.slotMinutes)
  const capacity = Number(ctx.body.capacity)
  if (!(weekday >= 1 && weekday <= 7) || !['AM', 'PM'].includes(period)) return fail(400, '请选择星期和上下午')
  if (!startTime || !endTime || toMin(endTime) <= toMin(startTime)) return fail(400, '结束时间要晚于开始时间')
  if (!(slotMinutes > 0) || !(capacity > 0)) return fail(400, '请填写时段长度和号源数')
  if (ctx.db.templates.some((item) => item.id !== current?.id && item.doctorId === doctor.id && item.weekday === weekday && item.period === period)) {
    return fail(400, '同一医生、同一星期、同一上下午只能有一条')
  }
  const target = current || { id: ++ctx.db.seq.template }
  target.doctorId = doctor.id
  target.departmentId = doctor.departmentId
  target.weekday = weekday
  target.period = period
  target.startTime = startTime
  target.endTime = endTime
  target.slotMinutes = slotMinutes
  target.capacity = capacity
  target.enabled = ctx.body.enabled !== false
  if (!current) ctx.db.templates.push(target)
  return ok(toTemplate(ctx.db, target))
}

function createTemplate(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  return writeTemplate(ctx, null)
}

function updateTemplate(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const current = ctx.db.templates.find((item) => item.id === ctx.params[0])
  if (!current) return fail(400, '模板不存在')
  return writeTemplate(ctx, current)
}

function deleteTemplate(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  ctx.db.templates = ctx.db.templates.filter((item) => item.id !== ctx.params[0])
  return ok(null)
}

function generate(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const start = ctx.body.startDate
  const end = ctx.body.endDate
  if (!/^\d{4}-\d{2}-\d{2}$/.test(start || '') || !/^\d{4}-\d{2}-\d{2}$/.test(end || '')) return fail(400, '请选择日期范围')
  if (start > end) return fail(400, '开始日期不能晚于结束日期')
  const dates = eachDate(start, end)
  if (!dates.length || dates.length > 31) return fail(400, '跨度最多 31 天')
  const wanted = Array.isArray(ctx.body.doctorIds) ? ctx.body.doctorIds.map(Number).filter(Boolean) : []
  const doctors = wanted.length
    ? wanted.map((id) => ctx.db.doctors.find((item) => item.id === id)).filter(Boolean)
    : ctx.db.doctors.filter((item) => item.enabled)
  let createdSchedules = 0
  let createdSlots = 0
  let skipped = 0
  dates.forEach((date) => {
    const weekday = weekdayOf(date)
    doctors.forEach((doctor) => {
      if (!doctor.enabled) {
        skipped += 1
        return
      }
      ctx.db.templates
        .filter((item) => item.enabled && item.doctorId === doctor.id && item.weekday === weekday)
        .forEach((tpl) => {
          if (ctx.db.schedules.some((item) => item.doctorId === doctor.id && item.workDate === date && item.period === tpl.period)) {
            skipped += 1
            return
          }
          const sch = addSchedule(ctx.db, tpl, date, ctx.body.publish === false ? 'UNPUBLISHED' : 'PUBLISHED')
          createdSchedules += 1
          createdSlots += sch.slots.length
        })
    })
  })
  return ok({ createdSchedules, createdSlots, skipped })
}

function adminSchedules(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  return ok(listSchedules(ctx.db, {
    from: ctx.query.from,
    to: ctx.query.to,
    departmentId: num(ctx.query.departmentId),
    doctorId: num(ctx.query.doctorId),
    publishedOnly: false
  }))
}

function setPublish(ctx, status) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const sch = ctx.db.schedules.find((item) => item.id === ctx.params[0])
  if (!sch) return fail(400, '排班不存在')
  if (status === 'UNPUBLISHED') {
    const slotIds = new Set(sch.slots.map((item) => item.id))
    if (ctx.db.appointments.some((item) => slotIds.has(item.slotId) && ACTIVE.includes(item.status))) {
      return fail(400, '仍有待支付、已预约、候诊中或就诊中的号，不能停挂')
    }
  }
  sch.status = status
  return ok(toSchedule(ctx.db, sch))
}

function deleteSchedule(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const sch = ctx.db.schedules.find((item) => item.id === ctx.params[0])
  if (!sch) return fail(400, '排班不存在')
  const slotIds = new Set(sch.slots.map((item) => item.id))
  if (ctx.db.appointments.some((item) => slotIds.has(item.slotId)) || sch.slots.some((item) => item.bookedCount > 0)) {
    return fail(400, '该排班已有挂号或号源占用，不能删除')
  }
  ctx.db.schedules = ctx.db.schedules.filter((item) => item.id !== sch.id)
  return ok(null)
}

function rules(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  return ok(ctx.db.rules.map((rule) => ({ ...rule })))
}

function writeRule(ctx, current) {
  const keyword = String(ctx.body.keyword || '').trim()
  const departmentId = Number(ctx.body.departmentId)
  if (!keyword) return fail(400, '请填写关键词')
  if (!ctx.db.departments.some((item) => item.id === departmentId)) return fail(400, '请选择科室')
  const urgency = ctx.body.urgency || 'NORMAL'
  if (!URGENCY_LABEL[urgency]) return fail(400, '紧急程度不正确')
  const target = current || { id: ++ctx.db.seq.rule }
  target.keyword = keyword
  target.departmentId = departmentId
  target.weight = Number(ctx.body.weight || 0)
  target.urgency = urgency
  target.redFlag = !!ctx.body.redFlag
  target.minAge = ctx.body.minAge == null || ctx.body.minAge === '' ? null : Number(ctx.body.minAge)
  target.maxAge = ctx.body.maxAge == null || ctx.body.maxAge === '' ? null : Number(ctx.body.maxAge)
  target.sex = ctx.body.sex || null
  target.enabled = ctx.body.enabled !== false
  target.advice = ctx.body.advice || null
  if (!current) ctx.db.rules.push(target)
  return ok({ ...target })
}

function createRule(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  return writeRule(ctx, null)
}

function updateRule(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const current = ctx.db.rules.find((item) => item.id === ctx.params[0])
  if (!current) return fail(400, '规则不存在')
  return writeRule(ctx, current)
}

function deleteRule(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  ctx.db.rules = ctx.db.rules.filter((item) => item.id !== ctx.params[0])
  return ok(null)
}

function adminUsers(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const role = ctx.query.role
  const keyword = String(ctx.query.keyword || '').trim()
  return ok(ctx.db.users.filter((item) => {
    if (role && item.role !== role) return false
    if (keyword && !`${item.username}${item.realName}${item.phone || ''}`.includes(keyword)) return false
    return true
  }).map((item) => ({
    id: item.id,
    username: item.username,
    realName: item.realName,
    role: item.role,
    phone: item.phone,
    sex: item.sex,
    age: item.age,
    status: item.status,
    noShowCount: userNoShow(ctx.db, item.id)
  })))
}

function userStatus(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const user = ctx.db.users.find((item) => item.id === ctx.params[0])
  if (!user) return fail(400, '用户不存在')
  if (!['ACTIVE', 'DISABLED'].includes(ctx.body.status)) return fail(400, '状态不正确')
  user.status = ctx.body.status
  return ok({ id: user.id, status: user.status })
}

function adminNoShows(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const from = ctx.query.from
  const to = ctx.query.to
  const departmentId = num(ctx.query.departmentId)
  return ok(ctx.db.noshows.filter((item) => {
    if (from && item.workDate < from) return false
    if (to && item.workDate > to) return false
    if (departmentId && item.departmentId !== departmentId) return false
    return true
  }).map((item) => ({
    id: item.id,
    appointmentId: item.appointmentId,
    appointmentNo: item.appointmentNo,
    visitorName: item.visitorName,
    doctorName: item.doctorName,
    departmentName: item.departmentName,
    workDate: item.workDate,
    reason: item.reason,
    recordedAt: item.recordedAt
  })))
}

function adminAppointments(ctx) {
  const err = gate(ctx, 'ADMIN')
  if (err) return err
  const date = ctx.query.date
  const status = ctx.query.status
  const departmentId = num(ctx.query.departmentId)
  const doctorId = num(ctx.query.doctorId)
  return ok(ctx.db.appointments.filter((item) => {
    if (date && item.workDate !== date) return false
    if (status && item.status !== status) return false
    if (departmentId && item.departmentId !== departmentId) return false
    if (doctorId && item.doctorId !== doctorId) return false
    return true
  }).sort((a, b) => b.createdAt.localeCompare(a.createdAt)).map((item) => toAppointment(ctx.db, item)))
}

export function demoQueueSoon() {
  const token = storageBox()?.getItem('token')
  const user = parseToken(token)
  if (!user) return
  const db = getDb()
  const ap = db.appointments.find((item) => item.userId === user.userId && item.status === 'CHECKED_IN')
  if (!ap) return
  const meta = queueMeta(db, ap)
  addMessage(db, {
    userId: user.userId,
    type: 'QUEUE_SOON',
    title: '即将轮到',
    content: `请留意叫号。${ap.visitorName} 的排队号是 ${ap.queueNo}，当前叫号 ${meta.currentQueueNo ?? '尚未开始'}，前面还有 ${meta.aheadCount ?? 0} 人。`,
    appointmentId: ap.id
  }, true)
  emitQueue(db, ap.doctorId, ap.workDate)
  save(db)
}

const routes = [
  ['post', /^\/auth\/login$/, login],
  ['post', /^\/auth\/register$/, register],
  ['get', /^\/auth\/me$/, me],
  ['put', /^\/patient\/profile$/, updateProfile],
  ['get', /^\/catalog\/departments$/, catalogDepartments],
  ['get', /^\/catalog\/departments\/(\d+)\/doctors$/, catalogDoctors],
  ['get', /^\/catalog\/departments\/(\d+)\/schedules$/, catalogDeptSchedules],
  ['get', /^\/catalog\/doctors\/(\d+)\/schedules$/, catalogDoctorSchedules],
  ['get', /^\/catalog\/doctors\/(\d+)$/, catalogDoctor],
  ['get', /^\/patient\/visitors$/, visitors],
  ['post', /^\/patient\/visitors$/, createVisitor],
  ['put', /^\/patient\/visitors\/(\d+)$/, updateVisitor],
  ['delete', /^\/patient\/visitors\/(\d+)$/, deleteVisitor],
  ['post', /^\/patient\/triage$/, triage],
  ['get', /^\/patient\/appointments$/, patientAppointments],
  ['post', /^\/patient\/appointments$/, createAppointment],
  ['get', /^\/patient\/appointments\/(\d+)\/queue$/, queueOf],
  ['post', /^\/patient\/appointments\/(\d+)\/pay$/, pay],
  ['post', /^\/patient\/appointments\/(\d+)\/cancel$/, cancelAppt],
  ['post', /^\/patient\/appointments\/(\d+)\/reschedule$/, reschedule],
  ['post', /^\/patient\/appointments\/(\d+)\/check-in$/, checkIn],
  ['get', /^\/patient\/appointments\/(\d+)$/, patientAppointment],
  ['get', /^\/patient\/messages\/unread-count$/, unread],
  ['get', /^\/patient\/messages$/, messages],
  ['post', /^\/patient\/messages\/(\d+)\/read$/, readMessage],
  ['get', /^\/doctor\/today$/, todayBoard],
  ['post', /^\/doctor\/call-next$/, callNext],
  ['post', /^\/doctor\/recall$/, recall],
  ['post', /^\/doctor\/skip$/, skip],
  ['post', /^\/doctor\/complete$/, complete],
  ['post', /^\/doctor\/no-show$/, doctorNoShow],
  ['get', /^\/doctor\/schedules$/, doctorSchedules],
  ['get', /^\/admin\/stats$/, stats],
  ['get', /^\/admin\/departments$/, adminDepartments],
  ['post', /^\/admin\/departments$/, createDepartment],
  ['put', /^\/admin\/departments\/(\d+)$/, updateDepartment],
  ['delete', /^\/admin\/departments\/(\d+)$/, disableDepartment],
  ['get', /^\/admin\/doctors$/, adminDoctors],
  ['post', /^\/admin\/doctors$/, createDoctor],
  ['put', /^\/admin\/doctors\/(\d+)$/, updateDoctor],
  ['delete', /^\/admin\/doctors\/(\d+)$/, disableDoctor],
  ['get', /^\/admin\/templates$/, adminTemplates],
  ['post', /^\/admin\/templates$/, createTemplate],
  ['put', /^\/admin\/templates\/(\d+)$/, updateTemplate],
  ['delete', /^\/admin\/templates\/(\d+)$/, deleteTemplate],
  ['post', /^\/admin\/schedules\/generate$/, generate],
  ['get', /^\/admin\/schedules$/, adminSchedules],
  ['post', /^\/admin\/schedules\/(\d+)\/publish$/, (ctx) => setPublish(ctx, 'PUBLISHED')],
  ['post', /^\/admin\/schedules\/(\d+)\/unpublish$/, (ctx) => setPublish(ctx, 'UNPUBLISHED')],
  ['delete', /^\/admin\/schedules\/(\d+)$/, deleteSchedule],
  ['get', /^\/admin\/triage-rules$/, rules],
  ['post', /^\/admin\/triage-rules$/, createRule],
  ['put', /^\/admin\/triage-rules\/(\d+)$/, updateRule],
  ['delete', /^\/admin\/triage-rules\/(\d+)$/, deleteRule],
  ['get', /^\/admin\/users$/, adminUsers],
  ['put', /^\/admin\/users\/(\d+)\/status$/, userStatus],
  ['get', /^\/admin\/noshows$/, adminNoShows],
  ['get', /^\/admin\/appointments$/, adminAppointments]
]

export function handleMock(config) {
  const db = getDb()
  sweep(db)
  const method = String(config.method || 'get').toLowerCase()
  const path = normalize(config.url || '')
  const ctx = {
    db,
    query: readQuery(config),
    body: readBody(config),
    user: parseToken(bearer(config))
  }
  for (const [routeMethod, re, fn] of routes) {
    if (routeMethod !== method) continue
    const match = path.match(re)
    if (!match) continue
    ctx.params = match.slice(1).map((item) => Number(item))
    const result = fn(ctx)
    save(db)
    return result
  }
  save(db)
  return fail(404, '接口不存在')
}
