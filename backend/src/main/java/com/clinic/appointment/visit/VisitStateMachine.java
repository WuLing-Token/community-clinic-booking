package com.clinic.appointment.visit;

import com.clinic.appointment.common.BusinessException;
import com.clinic.appointment.common.Labels;
import com.clinic.appointment.domain.VisitStatus;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 就诊状态机。过号是「就诊中 → 候诊中」的合法回退，其余逆向流转一律拒绝。
 */
public final class VisitStateMachine {

    private static final Map<VisitStatus, Set<VisitStatus>> ALLOWED = new EnumMap<>(VisitStatus.class);

    static {
        ALLOWED.put(VisitStatus.UNPAID, EnumSet.of(VisitStatus.BOOKED, VisitStatus.CANCELLED));
        ALLOWED.put(VisitStatus.BOOKED, EnumSet.of(VisitStatus.CHECKED_IN, VisitStatus.CANCELLED, VisitStatus.NO_SHOW));
        ALLOWED.put(VisitStatus.CHECKED_IN, EnumSet.of(VisitStatus.IN_VISIT));
        ALLOWED.put(VisitStatus.IN_VISIT, EnumSet.of(VisitStatus.COMPLETED, VisitStatus.CHECKED_IN));
        ALLOWED.put(VisitStatus.COMPLETED, EnumSet.noneOf(VisitStatus.class));
        ALLOWED.put(VisitStatus.CANCELLED, EnumSet.noneOf(VisitStatus.class));
        ALLOWED.put(VisitStatus.NO_SHOW, EnumSet.noneOf(VisitStatus.class));
    }

    private VisitStateMachine() {
    }

    public static boolean canTransit(VisitStatus from, VisitStatus to) {
        Set<VisitStatus> next = ALLOWED.get(from);
        return next != null && next.contains(to);
    }

    public static void transit(VisitStatus from, VisitStatus to) {
        if (!canTransit(from, to)) {
            throw new BusinessException("不允许的状态变更：" + Labels.visit(from) + " → " + Labels.visit(to));
        }
    }
}
