# 接口契约

本文是前后端的共同约定。未列出的路径不要另起一套。除登录、注册和 Swagger 外，请求都要带：

```
Authorization: Bearer <token>
```

服务端推送（SSE）使用 `text/event-stream`。浏览器 `EventSource` 不能自定义请求头，订阅必须把登录令牌放在查询参数里：`/api/patient/stream?access_token=<token>`、`/api/doctor/stream?access_token=<token>`。`access_token` 与登录返回的 `token` 相同。只有路径包含 `/stream` 时才接受该参数；其它接口只认请求头 `Authorization: Bearer <token>`。`/stream` 若同时带了请求头，请求头同样有效。

## 统一响应

成功：

```json
{ "code": 0, "message": "ok", "data": {} }
```

失败：

```json
{ "code": 400, "message": "号源已满", "data": null }
```

| code | 含义 |
| --- | --- |
| 0 | 成功 |
| 400 | 参数或业务错误，直接展示 message |
| 401 | 未登录或登录已过期 |
| 403 | 没有权限 |
| 404 | 接口不存在 |
| 500 | 未预期错误 |

时间格式：日期 `yyyy-MM-dd`，时间 `HH:mm:ss`，日期时间 `yyyy-MM-ddTHH:mm:ss`。金额为数字，单位元。

## 角色

| 角色 | 值 | 路径前缀 |
| --- | --- | --- |
| 患者 | `PATIENT` | `/api/patient/**`，以及登录后的 `/api/catalog/**` |
| 医生 | `DOCTOR` | `/api/doctor/**` |
| 管理员 | `ADMIN` | `/api/admin/**` |

`/api/catalog/**` 只要登录即可，三个角色都能查已发布号源。

## 就诊状态机

只允许下列流转，其它一律返回 400，文案：`不允许的状态变更：旧 → 新`。

```
待支付 UNPAID --支付--> 已预约 BOOKED
待支付 UNPAID --取消/超时--> 已取消 CANCELLED
已预约 BOOKED --签到--> 候诊中 CHECKED_IN
已预约 BOOKED --取消--> 已取消 CANCELLED
已预约 BOOKED --爽约--> 爽约 NO_SHOW
候诊中 CHECKED_IN --叫号--> 就诊中 IN_VISIT
就诊中 IN_VISIT --完成--> 已完成 COMPLETED
就诊中 IN_VISIT --过号--> 候诊中 CHECKED_IN
```

过号把 `passed` 设为 `true`，再次叫到时清回 `false`。已完成、已取消、爽约不能再变。

支付状态：`UNPAID` 待支付、`PAID` 已支付、`REFUNDED` 已退款、`CLOSED` 已关闭（未支付就取消）。

## 号源扣减

预约创建时占用号源，而不是等支付成功才占。

1. 对 `clinic_slot` 行执行 `SELECT ... FOR UPDATE`（已有 `ClinicSlotRepository.lockById`）。
2. `bookedCount < capacity` 才加 1；否则「号源已满」。
3. 实体上的 `version` 乐观锁同时生效，冲突时返回「号源繁忙，请重试」。
4. 同一就诊人不能重复占用同一号源。同一账号同一天有效挂号（待支付、已预约、候诊中、就诊中）默认不超过 `clinic.booking.max-per-day`（3）。
5. 取消、未支付超时都要把 `bookedCount` 减回去。爽约不归还号源。
6. 只有排班 `PUBLISHED`、时段未过期、且有剩余号源才能挂。

未支付订单的 `holdExpireAt = now + clinic.booking.hold-minutes`（默认 10 分钟）。定时任务扫描超时的 `UNPAID`（`holdExpireAt <= now`），改为 `CANCELLED`，支付单 `CLOSED`，释放号源，并写一条消息。改约仍处于待支付时，会按当前时间重新计算 `holdExpireAt`。

## 爽约

时段结束再过 `clinic.booking.noshow-grace-minutes`（默认 30 分钟）仍是 `BOOKED` 的，自动改为 `NO_SHOW`，并插入 `no_show_record`。医生也可以对「已预约且未签到」手动标记爽约。

同一就诊人在 `clinic.booking.noshow-window-days`（默认 90）天内爽约达到 `clinic.booking.noshow-limit`（默认 3）次，拒绝新的预约。计数按爽约记录的就诊日。爽约后，该单尚未发送的提醒改为 `CANCELLED`。

## 慢病复诊

就诊人 `chronicFlag = true` 时，挂号单复制 `chronicTags`，`chronicRevisit = true`。医生工作站显示「慢病」徽章。完成就诊时若未传 `followUpDate`，默认今天加 `clinic.follow-up.default-days`（30）天，并生成一条 `FOLLOW_UP` 待发送消息。该消息的 `planTime` 为复诊日当天 `08:00:00`，到点后由定时任务改为 `SENT` 并推送。

## 提醒

消息表即消息中心。即时事件直接 `SENT` 并通过 SSE 推送；就诊前提醒先存 `PENDING`，到 `planTime` 再改为 `SENT` 并推送。

| type | 何时 |
| --- | --- |
| `BOOKED` | 支付成功 |
| `CANCELLED` / `REFUND` | 取消已支付或未支付的号 |
| `PAY_TIMEOUT` | 超时关单 |
| `CHECK_IN` | 签到 |
| `QUEUE_CALL` | 叫号、重呼 |
| `QUEUE_SOON` | 下一位即将轮到 |
| `PASSED` | 过号 |
| `DAY_BEFORE` | 就诊前 24 小时 |
| `HOUR_BEFORE` | 就诊前 2 小时 |
| `NO_SHOW` | 记爽约 |
| `FOLLOW_UP` | 慢病复诊日 |
| `COMPLETED` | 就诊完成 |

取消挂号时，把该单尚未发送的提醒改为 `CANCELLED`。

SSE 事件名：`ping`（连上时）、`message`（一条消息对象）、`queue`（`{ "doctorId": 1, "workDate": "2026-12-15" }`，收到后重新拉队列）。

## 对象形状

科室：

```json
{
  "id": 1, "name": "全科", "code": "GP", "description": "", "location": "社区门诊1楼",
  "regFee": 10.00, "sortOrder": 1, "enabled": true, "doctorCount": 1
}
```

医生：

```json
{
  "id": 1, "userId": 2, "username": "doctor_zhang", "realName": "张伟", "phone": "13800001001",
  "departmentId": 1, "departmentName": "全科", "title": "主任医师",
  "specialty": "全科诊疗、慢病管理", "introduction": "", "enabled": true
}
```

周模板：

```json
{
  "id": 1, "doctorId": 1, "doctorName": "张伟", "departmentId": 1, "departmentName": "全科",
  "weekday": 1, "weekdayLabel": "周一", "period": "AM", "periodLabel": "上午",
  "startTime": "08:00:00", "endTime": "11:30:00", "slotMinutes": 30, "capacity": 2, "enabled": true
}
```

`weekday` 为 1 到 7，周一是 1。`period` 只有 `AM` 和 `PM`。

排班（含号源）：

```json
{
  "id": 1, "doctorId": 1, "doctorName": "张伟", "title": "主任医师",
  "departmentId": 1, "departmentName": "全科", "location": "社区门诊1楼",
  "workDate": "2026-12-16", "period": "AM", "periodLabel": "上午", "status": "PUBLISHED",
  "slots": [
    { "id": 10, "slotIndex": 1, "startTime": "08:00:00", "endTime": "08:30:00",
      "capacity": 2, "bookedCount": 1, "remaining": 1, "expired": false }
  ]
}
```

排班 `status`：`PUBLISHED`、`UNPUBLISHED`。

就诊人：

```json
{
  "id": 1, "name": "王小明", "relationship": "本人", "sex": "男", "age": 56,
  "phone": "13800002001", "idCard": null, "chronicFlag": true,
  "chronicTags": ["高血压", "糖尿病"], "chronicNote": "", "noShowCount": 0
}
```

挂号单：

```json
{
  "id": 1, "appointmentNo": "GH2026121600001", "visitorId": 1, "visitorName": "王小明",
  "visitorSex": "男", "visitorAge": 56, "chronicFlag": true, "chronicTags": ["高血压", "糖尿病"],
  "chronicRevisit": true, "departmentId": 1, "departmentName": "全科", "location": "社区门诊1楼",
  "doctorId": 1, "doctorName": "张伟", "doctorTitle": "主任医师",
  "workDate": "2026-12-16", "period": "AM", "periodLabel": "上午",
  "visitTime": "08:00:00", "visitEndTime": "08:30:00", "queueNo": 1,
  "status": "BOOKED", "statusLabel": "已预约", "regFee": 10.00,
  "payStatus": "PAID", "payStatusLabel": "已支付", "holdExpireAt": null,
  "symptomText": "头晕", "urgency": "NORMAL", "urgencyLabel": "一般",
  "diagnosis": null, "followUpDate": null, "passed": false, "cancelReason": null,
  "checkInAt": null, "calledAt": null, "finishedAt": null, "createdAt": "2026-12-15T09:00:00",
  "aheadCount": null, "currentQueueNo": null
}
```

`aheadCount` 仅候诊中有意义：前面还有几人（含正在就诊的 1 人）。未签到为 `null`。

消息：

```json
{
  "id": 1, "type": "BOOKED", "typeLabel": "预约成功", "title": "预约成功",
  "content": "您已成功预约…", "status": "SENT", "readFlag": false,
  "planTime": "2026-12-15T09:00:00", "sentTime": "2026-12-15T09:00:00", "appointmentId": 1
}
```

分诊结果：

```json
{
  "urgency": "EMERGENCY", "urgencyLabel": "急症", "redFlag": true,
  "advice": "急症建议立即就医。", "hits": ["胸痛"],
  "recommendations": [
    { "departmentId": 8, "departmentName": "急诊科", "location": "急诊门口", "regFee": 0,
      "score": 100, "confidence": 96, "reason": "匹配症状：胸痛" }
  ]
}
```

`urgency`：`NORMAL` 一般、`PRIORITY` 优先、`EMERGENCY` 急症。急症只提示立刻线下就医，不拦截其它科室的普通预约接口。

## 认证

### `POST /api/auth/register`

患者注册。成功后直接返回登录态，并自动建一条「本人」就诊人。

请求：`{ "username", "password", "realName", "phone", "sex", "age" }`

响应 `data`：`{ "token", "userId", "username", "realName", "role": "PATIENT" }`

### `POST /api/auth/login`

请求：`{ "username", "password" }`

响应与注册相同，`role` 为 `PATIENT`、`DOCTOR` 或 `ADMIN`。

### `GET /api/auth/me`

响应 `data`：`{ "userId", "username", "realName", "role", "phone", "email", "sex", "age", "idCard", "status" }`

## 号源目录

### `GET /api/catalog/departments`

只返回启用科室。`data` 为科室数组。

### `GET /api/catalog/departments/{id}/doctors`

`data` 为该科室启用医生数组。

### `GET /api/catalog/doctors/{id}`

`data` 为单个医生。

### `GET /api/catalog/doctors/{id}/schedules?from=yyyy-MM-dd&to=yyyy-MM-dd`

### `GET /api/catalog/departments/{id}/schedules?from&to`

`data` 为已发布排班数组（含 slots）。患者端只看 `PUBLISHED`。

## 患者

### `PUT /api/patient/profile`

请求：`{ "realName", "phone", "email", "sex", "age", "idCard" }`

响应为 `/api/auth/me` 的形状。

### `GET /api/patient/visitors`

`data` 为就诊人数组。

### `POST /api/patient/visitors`

### `PUT /api/patient/visitors/{id}`

请求：`{ "name", "relationship", "sex", "age", "phone", "idCard", "chronicFlag", "chronicTags": ["高血压"], "chronicNote" }`

`relationship`：本人、父母、子女、配偶、其他。`chronicTags` 建议值：高血压、糖尿病、冠心病、脑卒中、慢阻肺、哮喘。

### `DELETE /api/patient/visitors/{id}`

不能删除当前唯一的「本人」，也不能删除仍有未完成挂号的就诊人。

### `POST /api/patient/triage`

请求：`{ "symptomText", "tags": ["发热"], "age", "sex" }`

响应为分诊结果。规则来自 `triage_rule`，管理员可改。

### `POST /api/patient/appointments`

请求：`{ "slotId", "visitorId", "symptomText", "tags": [] }`

创建待支付挂号和支付单，占用号源。响应为挂号单，`status = UNPAID`。

### `GET /api/patient/appointments?status=`

`status` 可空。`data` 为挂号单数组，按创建时间倒序。

### `GET /api/patient/appointments/{id}`

### `POST /api/patient/appointments/{id}/pay`

模拟支付，无请求体。`UNPAID → BOOKED`，支付单 `PAID`，写「预约成功」消息；若就诊前提醒时间仍在未来，再写 `DAY_BEFORE`、`HOUR_BEFORE` 两条 `PENDING`。重复支付返回当前挂号单。

### `POST /api/patient/appointments/{id}/cancel`

请求：`{ "reason" }`，可空，也可以不传请求体。仅 `UNPAID`、`BOOKED` 可取消。已支付则退款（`REFUNDED`），未支付则支付单 `CLOSED`。两种情况都释放号源。响应为挂号单。

### `POST /api/patient/appointments/{id}/reschedule`

请求：`{ "slotId" }`。仅 `UNPAID`、`BOOKED`。先按号源 id 顺序加行锁，释放原号源再占用新号源，规则与新建预约相同（未发布、已过期、号源已满、同一就诊人重复占用、当日上限、爽约上限）。改到当前号源时直接返回原挂号单。待支付会刷新 `holdExpireAt`，挂号费改为新科室价格；已支付不改金额。已支付时作废旧的待发送提醒，并按新的就诊时间重新生成仍在未来的就诊前提醒。不新增消息类型。响应为挂号单。

### `POST /api/patient/appointments/{id}/check-in`

仅就诊日当天、状态为 `BOOKED`。变为 `CHECKED_IN`。排队号在签到时分配，按「医生 + 就诊日 + 上下午」从 1 递增。响应为挂号单。`aheadCount` 只统计同一上下午里仍在候诊、且会排在自己前面的人，并加上正在就诊的 1 人。

### `GET /api/patient/appointments/{id}/queue`

```json
{
  "appointmentId": 1, "status": "CHECKED_IN", "statusLabel": "候诊中",
  "queueNo": 3, "aheadCount": 1, "currentVisitorName": "李婷", "currentQueueNo": 2,
  "doctorName": "张伟", "departmentName": "全科", "location": "社区门诊1楼", "passed": false
}
```

### `GET /api/patient/messages`

### `POST /api/patient/messages/{id}/read`

### `GET /api/patient/messages/unread-count`

`data`：`{ "count": 1 }`。只计 `SENT` 且未读。

### `GET /api/patient/stream?access_token=`

`text/event-stream`。

## 医生工作站

### `GET /api/doctor/today?date=yyyy-MM-dd`

`date` 默认今天。

```json
{
  "date": "2026-12-15", "doctorId": 1, "doctorName": "张伟", "departmentName": "全科",
  "waitingCount": 2, "inVisit": {}, "completedCount": 1, "bookedCount": 3, "noShowCount": 0,
  "items": []
}
```

`items` 是当天挂号单，按排队号排序。`inVisit` 是当前 `IN_VISIT` 的那一张，没有则为 `null`。慢病单 `chronicRevisit = true`。

### `POST /api/doctor/call-next`

无请求体。若已有就诊中的患者，返回「请先完成或过号当前患者」。否则取第一位候诊（上午先于下午，未过号优先，再按排队号）改为 `IN_VISIT`，推送叫号；若后面还有人，给下一位推「即将轮到」。没有候诊患者时返回「当前没有候诊患者」。响应为被叫到的挂号单。

`recall`、`skip`、`complete`、`no-show` 的响应 `data` 同样是挂号单。没有就诊中的患者时，重呼和过号返回「当前没有就诊中的患者」。

### `POST /api/doctor/recall`

重呼当前就诊中的患者，状态不变，再推一次 `QUEUE_CALL`。

### `POST /api/doctor/skip`

当前 `IN_VISIT → CHECKED_IN`，`passed = true`，推送过号。

### `POST /api/doctor/complete`

请求：`{ "appointmentId", "diagnosis", "followUpDate" }`

`diagnosis` 必填。慢病患者未传复诊日时按默认间隔填写。

### `POST /api/doctor/no-show`

请求：`{ "appointmentId" }`

仅 `BOOKED`。写 `no_show_record` 和消息。

### `GET /api/doctor/schedules?from&to`

本人排班，含未发布。

### `GET /api/doctor/stream?access_token=`

与患者 SSE 相同。

## 管理端

### `GET /api/admin/stats?from&to&departmentId&doctorId`

默认近 7 天。比率是 0 到 100 的数字，保留一位小数。

```json
{
  "from": "2026-12-09", "to": "2026-12-15",
  "slotCapacity": 100, "slotUsed": 40, "slotUsageRate": 40.0,
  "visitCount": 20, "bookingCount": 35, "noShowCount": 3, "noShowRate": 8.6,
  "daily": [
    { "date": "2026-12-15", "bookings": 5, "visits": 3, "noShow": 1,
      "slotCapacity": 20, "slotUsed": 8, "usageRate": 40.0 }
  ],
  "byDepartment": [
    { "id": 1, "name": "全科", "bookings": 5, "visits": 3, "noShow": 1,
      "slotCapacity": 20, "slotUsed": 8, "usageRate": 40.0 }
  ],
  "byDoctor": [
    { "id": 1, "name": "张伟", "departmentName": "全科", "bookings": 5, "visits": 3,
      "noShow": 1, "slotCapacity": 20, "slotUsed": 8, "usageRate": 40.0 }
  ],
  "statusPie": [{ "name": "已完成", "value": 20 }, { "name": "爽约", "value": 3 }]
}
```

号源使用率 = 已占用 / 容量。就诊量 = `COMPLETED`。预约量 = 已支付且未取消（已预约、候诊中、就诊中、已完成、爽约）。爽约率 = 爽约 / 预约量。

### 科室

`GET /api/admin/departments` 含停用。

`POST /api/admin/departments`、`PUT /api/admin/departments/{id}`

请求：`{ "name", "code", "description", "location", "regFee", "sortOrder", "enabled" }`

`DELETE /api/admin/departments/{id}` 只停用，不物理删除。

### 医生

`GET /api/admin/doctors`

`POST /api/admin/doctors`

请求：`{ "username", "password", "realName", "phone", "departmentId", "title", "specialty", "introduction" }`

同时创建 `DOCTOR` 账号。

`PUT /api/admin/doctors/{id}`：`{ "realName", "phone", "departmentId", "title", "specialty", "introduction", "enabled" }`

`DELETE /api/admin/doctors/{id}` 只停用。

### 周模板

`GET /api/admin/templates?doctorId=`

`POST /api/admin/templates`、`PUT /api/admin/templates/{id}`

请求：`{ "doctorId", "weekday", "period", "startTime", "endTime", "slotMinutes", "capacity", "enabled" }`

同一医生、同一星期、同一上下午只能有一条。已生成的具体排班不随模板自动改写。

`DELETE /api/admin/templates/{id}` 物理删除模板，不删已生成排班。

### 排班

`POST /api/admin/schedules/generate`

请求：`{ "doctorIds": [1], "startDate", "endDate", "publish": true }`

`doctorIds` 为空表示全部启用医生。按启用的周模板，在日期范围内按星期生成半天排班，并把起止时间按 `slotMinutes` 切成号源，每段容量为 `capacity`。尾段不足一个粒度时仍生成一段，结束时间对齐班次结束。已存在的「医生 + 日期 + 上下午」跳过，因此重复生成是幂等的；并发同时生成同一条时返回数据冲突。跨度最多 31 天。`from` / `to` 都省略时，排班查询默认从今天起 14 天。

响应：`{ "createdSchedules": 10, "createdSlots": 70, "skipped": 2 }`

`GET /api/admin/schedules?from&to&departmentId&doctorId`

`POST /api/admin/schedules/{id}/publish`

`POST /api/admin/schedules/{id}/unpublish`

若仍有待支付、已预约、候诊中、就诊中的号，不能停挂。

`DELETE /api/admin/schedules/{id}`

仅当该排班没有任何挂号且号源占用为 0。

### 分诊规则

`GET /api/admin/triage-rules`

`POST` / `PUT /api/admin/triage-rules/{id}`

请求：`{ "keyword", "departmentId", "weight", "urgency", "redFlag", "minAge", "maxAge", "sex", "enabled", "advice" }`

`DELETE /api/admin/triage-rules/{id}`

### 用户与爽约

`GET /api/admin/users?role=&keyword=`

`data`：`[{ "id", "username", "realName", "role", "phone", "sex", "age", "status", "noShowCount" }]`

`PUT /api/admin/users/{id}/status`

请求：`{ "status": "ACTIVE" }` 或 `DISABLED`。

`GET /api/admin/noshows?from&to&departmentId`

`data`：`[{ "id", "appointmentId", "appointmentNo", "visitorName", "doctorName", "departmentName", "workDate", "reason", "recordedAt" }]`

### 挂号查询

`GET /api/admin/appointments?date&status&departmentId&doctorId`

`data` 为挂号单数组。

## 已实现与待实现

除认证外，上表业务接口均已实现。路径和字段不要改名。新增的改约接口见患者端 `reschedule`。
