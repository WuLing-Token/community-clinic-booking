#!/usr/bin/env bash
# 后端端到端验收：管理员排班发布 → 患者预约支付签到 → 医生叫号完成 → 消息与统计。
# 依赖已启动的后端。默认 http://localhost:8080 ，可用 BASE_URL 覆盖。
# 可重复运行：每次占用张伟当天仍有余号且未过期的时段；当天号满时会失败并说明原因。
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
BASE_URL="${BASE_URL%/}"

fail() {
  echo "失败: $*" >&2
  if [[ -n "${BODY:-}" ]]; then
    echo "响应: $BODY" >&2
  fi
  exit 1
}

request() {
  local method="$1" path="$2" token="${3:-}" body="${4:-}"
  local raw
  local args=(-sS -X "$method" -H "Accept: application/json" -H "Content-Type: application/json")
  if [[ -n "$token" ]]; then
    args+=(-H "Authorization: Bearer $token")
  fi
  if [[ -n "$body" ]]; then
    args+=(--data "$body")
  fi
  raw="$(curl "${args[@]}" -w $'\n%{http_code}' "$BASE_URL$path")" || fail "请求 $method $path 失败"
  HTTP_CODE="${raw##*$'\n'}"
  BODY="${raw%$'\n'*}"
}

expect_ok() {
  local step="$1"
  python3 -c 'import json,sys; d=json.loads(sys.argv[1]);
assert d.get("code")==0, d
' "$BODY" || fail "$step 业务失败，HTTP $HTTP_CODE"
}

login() {
  request POST /api/auth/login "" "{\"username\":\"$1\",\"password\":\"$2\"}"
  expect_ok "登录 $1"
  python3 -c 'import json,sys; d=json.loads(sys.argv[1]); print(d["data"]["token"]); print(d["data"]["role"])' "$BODY"
}

echo "== 检查 Swagger UI =="
swagger_code="$(curl -sS -o /dev/null -w '%{http_code}' -L "$BASE_URL/swagger-ui.html")" || fail "无法打开 Swagger"
[[ "$swagger_code" == "200" ]] || fail "Swagger UI 期望 200，实际 $swagger_code"
echo "Swagger UI 可打开（/swagger-ui.html 最终 HTTP $swagger_code）"

echo "== 登录 =="
mapfile -t admin_login < <(login admin admin123)
ADMIN_TOKEN="${admin_login[0]}"
[[ "${admin_login[1]}" == "ADMIN" ]] || fail "admin 角色不是 ADMIN"
mapfile -t doctor_login < <(login doctor_zhang doctor123)
DOCTOR_TOKEN="${doctor_login[0]}"
[[ "${doctor_login[1]}" == "DOCTOR" ]] || fail "doctor_zhang 角色不是 DOCTOR"
mapfile -t patient_login < <(login patient_wang patient123)
PATIENT_TOKEN="${patient_login[0]}"
[[ "${patient_login[1]}" == "PATIENT" ]] || fail "patient_wang 角色不是 PATIENT"

request GET /api/admin/doctors "$ADMIN_TOKEN"
expect_ok "查询医生"
DOCTOR_ID="$(python3 -c 'import json,sys; d=json.loads(sys.argv[1]);
rows=[x for x in d["data"] if x.get("username")=="doctor_zhang"];
assert rows, "没有 doctor_zhang"; print(rows[0]["id"])' "$BODY")"

request GET /api/doctor/today "$DOCTOR_TOKEN"
expect_ok "医生当日列表"
TODAY="$(python3 -c 'import json,sys; print(json.loads(sys.argv[1])["data"]["date"])' "$BODY")"
python3 -c 'import json,sys; d=json.loads(sys.argv[1])["data"];
assert d.get("inVisit") is None, d' "$BODY" || fail "叫号前 inVisit 应为 null"
echo "服务器今天是 $TODAY，叫号前 inVisit 为 null"

request GET /api/patient/visitors "$PATIENT_TOKEN"
expect_ok "查询就诊人"
VISITOR_ID="$(python3 -c 'import json,sys; d=json.loads(sys.argv[1]);
rows=[x for x in d["data"] if x.get("name")=="王小明" and x.get("chronicFlag") is True];
assert rows, d["data"]; print(rows[0]["id"])' "$BODY")"
echo "就诊人王小明 id=$VISITOR_ID，慢病标识为真"

WEEKDAY="$(python3 -c 'import datetime,sys; print(datetime.date.fromisoformat(sys.argv[1]).isoweekday())' "$TODAY")"

echo "== 周模板与排班 =="
request GET "/api/admin/templates?doctorId=$DOCTOR_ID" "$ADMIN_TOKEN"
expect_ok "查询周模板"
HAS_PM="$(python3 -c 'import json,sys; d=json.loads(sys.argv[1]);
print(any(x.get("weekday")==int(sys.argv[2]) and x.get("period")=="PM" and x.get("enabled") for x in d["data"]))' "$BODY" "$WEEKDAY")"
if [[ "$HAS_PM" != "True" ]]; then
  request POST /api/admin/templates "$ADMIN_TOKEN" "{\"doctorId\":$DOCTOR_ID,\"weekday\":$WEEKDAY,\"period\":\"PM\",\"startTime\":\"13:00:00\",\"endTime\":\"15:00:00\",\"slotMinutes\":30,\"capacity\":3,\"enabled\":true}"
  expect_ok "创建下午周模板"
  echo "已为星期 $WEEKDAY 创建下午模板 13:00-15:00"
else
  echo "星期 $WEEKDAY 的下午模板已存在，直接使用"
fi

request POST /api/admin/schedules/generate "$ADMIN_TOKEN" "{\"doctorIds\":[$DOCTOR_ID],\"startDate\":\"$TODAY\",\"endDate\":\"$TODAY\",\"publish\":true}"
expect_ok "按周模板生成并发布"
echo "生成结果: $(python3 -c 'import json,sys; print(json.loads(sys.argv[1])["data"])' "$BODY")"

request GET "/api/catalog/doctors/$DOCTOR_ID/schedules?from=$TODAY&to=$TODAY" "$PATIENT_TOKEN"
expect_ok "患者查看已发布号源"
SCHEDULE_BODY="$BODY"
request GET "/api/patient/appointments?status=" "$PATIENT_TOKEN"
expect_ok "查询已有挂号"
SLOT_PICK="$(python3 -c '
import json, sys
from datetime import datetime, timedelta
schedules = json.loads(sys.argv[1])
appointments = json.loads(sys.argv[2])["data"]
taken_status = {"UNPAID", "BOOKED", "CHECKED_IN", "IN_VISIT", "COMPLETED", "NO_SHOW"}
taken_times = set()
for row in appointments:
    if row.get("workDate") == sys.argv[3] and row.get("doctorName") == "张伟" and row.get("status") in taken_status:
        taken_times.add(row.get("visitTime"))
slots = []
for sch in schedules["data"]:
    if sch.get("status") != "PUBLISHED":
        continue
    for sl in sch.get("slots") or []:
        if sl.get("expired") or int(sl.get("remaining") or 0) <= 0:
            continue
        if sl.get("startTime") in taken_times:
            continue
        slots.append(sl)
if not slots:
    sys.exit(2)
def parse(t):
    return datetime.strptime(t, "%H:%M:%S")
slots.sort(key=lambda s: s["startTime"])
first = parse(slots[0]["startTime"])
later = [s for s in slots if parse(s["startTime"]) >= first + timedelta(hours=3)]
chosen = later[0] if later else slots[-1]
print(chosen["id"])
print(chosen["startTime"])
print(chosen["endTime"])
print("1" if later else "0")
' "$SCHEDULE_BODY" "$BODY" "$TODAY")" || fail "今天没有未过期、有剩余、且王小明尚未占用的号源。"
mapfile -t slot_lines <<< "$SLOT_PICK"
SLOT_ID="${slot_lines[0]}"
SLOT_START="${slot_lines[1]}"
SLOT_END="${slot_lines[2]}"
EXPECT_HOUR_BEFORE="${slot_lines[3]}"
echo "选用号源 $SLOT_ID $SLOT_START-$SLOT_END"

echo "== 预约、支付、签到 =="
request GET "/api/admin/stats?from=$TODAY&to=$TODAY&doctorId=$DOCTOR_ID" "$ADMIN_TOKEN"
expect_ok "排班后的统计基线"
BEFORE_STATS="$BODY"

request POST /api/patient/appointments "$PATIENT_TOKEN" "{\"slotId\":$SLOT_ID,\"visitorId\":$VISITOR_ID,\"symptomText\":\"头晕，血压偏高\",\"tags\":[\"头晕\"]}"
expect_ok "创建预约"
APPT_ID="$(python3 -c 'import json,sys; d=json.loads(sys.argv[1])["data"];
assert d["status"]=="UNPAID", d
assert d["payStatus"]=="UNPAID", d
assert d["visitorName"]=="王小明", d
assert d["chronicFlag"] is True, d
print(d["id"])' "$BODY")"
echo "预约 $APPT_ID 状态 UNPAID，已占号"

request POST "/api/patient/appointments/$APPT_ID/pay" "$PATIENT_TOKEN"
expect_ok "模拟支付"
python3 -c 'import json,sys; d=json.loads(sys.argv[1])["data"];
assert d["status"]=="BOOKED" and d["statusLabel"]=="已预约", d
assert d["payStatus"]=="PAID" and d["payStatusLabel"]=="已支付", d' "$BODY" || fail "支付后状态不是已预约/已支付"

request GET /api/patient/messages "$PATIENT_TOKEN"
expect_ok "支付后的消息中心"
python3 -c 'import json,sys; d=json.loads(sys.argv[1])["data"]; aid=int(sys.argv[2]); expect_hour=sys.argv[3]=="1"
booked=[m for m in d if m.get("appointmentId")==aid and m.get("type")=="BOOKED"]
assert booked and booked[0]["status"]=="SENT", booked
hours=[m for m in d if m.get("appointmentId")==aid and m.get("type")=="HOUR_BEFORE"]
days=[m for m in d if m.get("appointmentId")==aid and m.get("type")=="DAY_BEFORE"]
if expect_hour:
    assert hours and hours[0]["status"]=="PENDING", hours
else:
    print("就诊前两小时提醒不在未来，按契约可以不生成")
if days and days[0]["status"] not in ("PENDING","CANCELLED"):
    raise SystemExit(days)
' "$BODY" "$APPT_ID" "$EXPECT_HOUR_BEFORE" || fail "消息中心缺少预约成功或就诊前提醒"
echo "消息中心已有预约成功通知"

request POST "/api/patient/appointments/$APPT_ID/check-in" "$PATIENT_TOKEN"
expect_ok "签到"
python3 -c 'import json,sys; d=json.loads(sys.argv[1])["data"];
assert d["status"]=="CHECKED_IN", d
assert d.get("queueNo") not in (None, 0), d' "$BODY" || fail "签到后不是候诊中或没有排队号"
echo "已签到"

echo "== 叫号时的 SSE =="
SSE_FILE="$(mktemp)"
curl -N -sS --max-time 20 "$BASE_URL/api/patient/stream?access_token=$PATIENT_TOKEN" >"$SSE_FILE" &
SSE_PID=$!
cleanup() { kill "$SSE_PID" >/dev/null 2>&1 || true; }
trap cleanup EXIT
for _ in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18 19 20; do
  if grep -q "ping" "$SSE_FILE"; then
    break
  fi
  sleep 0.25
done
grep -q "ping" "$SSE_FILE" || fail "SSE 连接后没有收到 ping，内容: $(cat "$SSE_FILE")"

request POST /api/doctor/call-next "$DOCTOR_TOKEN"
expect_ok "叫号"
python3 -c 'import json,sys; d=json.loads(sys.argv[1])["data"];
assert d["id"]==int(sys.argv[2]), d
assert d["status"]=="IN_VISIT", d' "$BODY" "$APPT_ID" || fail "叫号没有把当前患者改为就诊中"

for _ in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18 19 20; do
  if grep -q "queue" "$SSE_FILE" && grep -q "message" "$SSE_FILE"; then
    break
  fi
  sleep 0.25
done
grep -q "queue" "$SSE_FILE" || fail "叫号时 SSE 没有 queue 事件，内容: $(cat "$SSE_FILE")"
grep -q "message" "$SSE_FILE" || fail "叫号时 SSE 没有 message 事件，内容: $(cat "$SSE_FILE")"
cleanup
trap - EXIT
echo "SSE 在叫号时收到 ping、queue、message"

request GET "/api/doctor/today?date=$TODAY" "$DOCTOR_TOKEN"
expect_ok "叫号后的当日列表"
python3 -c 'import json,sys; d=json.loads(sys.argv[1])["data"];
assert d.get("inVisit") and d["inVisit"]["id"]==int(sys.argv[2]), d' "$BODY" "$APPT_ID" || fail "当日列表的 inVisit 不是正在就诊的患者"

echo "== 完成就诊（慢病复诊） =="
request POST /api/doctor/complete "$DOCTOR_TOKEN" "{\"appointmentId\":$APPT_ID,\"diagnosis\":\"血压控制尚可，继续现用药\"}"
expect_ok "完成就诊"
python3 -c 'import datetime,json,sys
d=json.loads(sys.argv[1])["data"]
expect=(datetime.date.fromisoformat(sys.argv[2]) + datetime.timedelta(days=30)).isoformat()
assert d["status"]=="COMPLETED", d
assert d["chronicRevisit"] is True, d
assert d["followUpDate"]==expect, (d.get("followUpDate"), expect)
assert d["diagnosis"]=="血压控制尚可，继续现用药", d
' "$BODY" "$TODAY" || fail "完成就诊后的复诊日或慢病标记不对"
echo "已完成，复诊日为今天加 30 天"

request GET /api/patient/messages "$PATIENT_TOKEN"
expect_ok "完成后的消息中心"
MESSAGES_BODY="$BODY"
request GET /api/patient/messages/unread-count "$PATIENT_TOKEN"
expect_ok "未读数"
python3 -c 'import json,sys
messages=json.loads(sys.argv[1])["data"]
unread=json.loads(sys.argv[2])["data"]["count"]
aid=int(sys.argv[3])
mine=[m for m in messages if m.get("appointmentId")==aid]
types={m["type"]: m["status"] for m in mine}
assert types.get("COMPLETED")=="SENT", types
assert types.get("FOLLOW_UP")=="PENDING", types
assert types.get("QUEUE_CALL")=="SENT", types
sent_unread=sum(1 for m in messages if m.get("status")=="SENT" and not m.get("readFlag"))
assert unread==sent_unread, (unread, sent_unread)
' "$MESSAGES_BODY" "$BODY" "$APPT_ID" || fail "消息中心缺少完成/复诊提醒，或未读数把未发送消息算进去了"
echo "消息中心有就诊完成和慢病复诊提醒，未读数只计已发送"

echo "== 统计 =="
request GET "/api/admin/stats?from=$TODAY&to=$TODAY&doctorId=$DOCTOR_ID" "$ADMIN_TOKEN"
expect_ok "完成后的统计"
python3 -c 'import json,sys
from decimal import Decimal, ROUND_HALF_UP
before=json.loads(sys.argv[1])["data"]
after=json.loads(sys.argv[2])["data"]
def rate(n, d):
    if d <= 0:
        return Decimal("0.0")
    return (Decimal(n)*Decimal(100)/Decimal(d)).quantize(Decimal("0.1"), rounding=ROUND_HALF_UP)
assert after["visitCount"]==before["visitCount"]+1, (before["visitCount"], after["visitCount"])
assert after["bookingCount"]==before["bookingCount"]+1, (before["bookingCount"], after["bookingCount"])
assert after["noShowCount"]==before["noShowCount"], (before["noShowCount"], after["noShowCount"])
assert after["slotUsed"]==before["slotUsed"]+1, (before["slotUsed"], after["slotUsed"])
assert after["slotCapacity"]==before["slotCapacity"], (before["slotCapacity"], after["slotCapacity"])
assert Decimal(str(after["slotUsageRate"]))==rate(after["slotUsed"], after["slotCapacity"])
assert Decimal(str(after["noShowRate"]))==rate(after["noShowCount"], after["bookingCount"])
doctors=after.get("byDoctor") or []
assert any(x.get("name")=="张伟" and x.get("visits",0)>=1 for x in doctors), doctors
' "$BEFORE_STATS" "$BODY" || fail "统计口径和本次就诊对不上"
echo "统计：就诊量 +1，预约量 +1，占用号源 +1，使用率和爽约率与口径一致"
echo "端到端流程通过"
