package com.clinic.appointment.visit;

import com.clinic.appointment.common.BusinessException;
import com.clinic.appointment.domain.VisitStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 就诊状态机已在骨架落地，按 docs/api.md 的合法边逐条核对。
 */
@DisplayName("就诊状态机")
class VisitStateMachineTest {

    private static final Set<String> 合法边 = Set.of(
            "UNPAID->BOOKED",
            "UNPAID->CANCELLED",
            "BOOKED->CHECKED_IN",
            "BOOKED->CANCELLED",
            "BOOKED->NO_SHOW",
            "CHECKED_IN->IN_VISIT",
            "IN_VISIT->COMPLETED",
            "IN_VISIT->CHECKED_IN");

    @Test
    @DisplayName("合法流转：待支付到已预约、签到、叫号、完成，以及取消、爽约和过号")
    void 合法流转全部放行() {
        for (VisitStatus from : VisitStatus.values()) {
            for (VisitStatus to : VisitStatus.values()) {
                if (!合法边.contains(键(from, to))) {
                    continue;
                }
                assertTrue(VisitStateMachine.canTransit(from, to), 键(from, to));
                assertDoesNotThrow(() -> VisitStateMachine.transit(from, to));
            }
        }
        assertEquals(8, 合法边.size());
    }

    @Test
    @DisplayName("非法流转被拒绝：待支付不能直接完成，已完成不能再签到，已取消不能再支付")
    void 关键非法流转返回明确错误码() {
        拒绝(VisitStatus.UNPAID, VisitStatus.COMPLETED, "待支付", "已完成");
        拒绝(VisitStatus.COMPLETED, VisitStatus.CHECKED_IN, "已完成", "候诊中");
        拒绝(VisitStatus.CANCELLED, VisitStatus.BOOKED, "已取消", "已预约");
        拒绝(VisitStatus.COMPLETED, VisitStatus.UNPAID, "已完成", "待支付");
        拒绝(VisitStatus.NO_SHOW, VisitStatus.CHECKED_IN, "爽约", "候诊中");
        拒绝(VisitStatus.CANCELLED, VisitStatus.BOOKED, "已取消", "已预约");
    }

    @Test
    @DisplayName("契约之外的状态对全部返回 400")
    void 契约之外的流转全部拒绝() {
        for (VisitStatus from : VisitStatus.values()) {
            for (VisitStatus to : VisitStatus.values()) {
                String key = 键(from, to);
                if (合法边.contains(key)) {
                    assertTrue(VisitStateMachine.canTransit(from, to), key);
                    continue;
                }
                assertFalse(VisitStateMachine.canTransit(from, to), key);
                拒绝(from, to, 文案(from), 文案(to));
            }
        }
    }

    private static void 拒绝(VisitStatus from, VisitStatus to, String 旧文案, String 新文案) {
        BusinessException ex = assertThrows(BusinessException.class, () -> VisitStateMachine.transit(from, to));
        assertEquals(400, ex.getCode(), 键(from, to));
        assertEquals("不允许的状态变更：" + 旧文案 + " → " + 新文案, ex.getMessage());
    }

    private static String 键(VisitStatus from, VisitStatus to) {
        return from.name() + "->" + to.name();
    }

    private static String 文案(VisitStatus status) {
        return switch (status) {
            case UNPAID -> "待支付";
            case BOOKED -> "已预约";
            case CHECKED_IN -> "候诊中";
            case IN_VISIT -> "就诊中";
            case COMPLETED -> "已完成";
            case CANCELLED -> "已取消";
            case NO_SHOW -> "爽约";
        };
    }
}
