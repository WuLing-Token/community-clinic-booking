package com.clinic.appointment.common;

import com.clinic.appointment.domain.VisitStatus;

import java.util.EnumSet;
import java.util.Set;

/**
 * 号源占用与统计用到的状态集合。
 */
public final class VisitSets {

    /** 仍占着当天名额：待支付、已预约、候诊、就诊中。 */
    public static final Set<VisitStatus> ACTIVE = EnumSet.of(
            VisitStatus.UNPAID, VisitStatus.BOOKED, VisitStatus.CHECKED_IN, VisitStatus.IN_VISIT);

    /** 同一就诊人不能再次占用该号源的状态（取消除外，爽约和完成也不释放名额）。 */
    public static final Set<VisitStatus> SLOT_TAKEN = EnumSet.of(
            VisitStatus.UNPAID, VisitStatus.BOOKED, VisitStatus.CHECKED_IN, VisitStatus.IN_VISIT,
            VisitStatus.COMPLETED, VisitStatus.NO_SHOW);

    /** 已支付且未取消，计入预约量。 */
    public static final Set<VisitStatus> COUNTED_BOOKING = EnumSet.of(
            VisitStatus.BOOKED, VisitStatus.CHECKED_IN, VisitStatus.IN_VISIT,
            VisitStatus.COMPLETED, VisitStatus.NO_SHOW);

    private VisitSets() {
    }
}
