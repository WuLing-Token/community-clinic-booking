package com.clinic.appointment.common;

import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.VisitStatus;

import java.util.Comparator;
import java.util.List;

/**
 * 候诊顺序：上午先于下午，未过号优先，再按排队号。
 * aheadCount 含正在就诊的 1 人。
 */
public final class QueuePositions {

    public static final Comparator<Appointment> CALL_ORDER = Comparator
            .comparingInt((Appointment row) -> "AM".equals(row.getPeriod()) ? 0 : 1)
            .thenComparingInt(row -> Boolean.TRUE.equals(row.getPassed()) ? 1 : 0)
            .thenComparingInt(row -> row.getQueueNo() == null ? Integer.MAX_VALUE : row.getQueueNo())
            .thenComparingLong(row -> row.getId() == null ? Long.MAX_VALUE : row.getId());

    private QueuePositions() {
    }

    public record Snapshot(Integer aheadCount, Integer currentQueueNo, String currentVisitorName) {
    }

    public static Snapshot of(Appointment self, List<Appointment> periodPeers) {
        Appointment inVisit = null;
        for (Appointment peer : periodPeers) {
            if (peer.getStatus() == VisitStatus.IN_VISIT) {
                inVisit = peer;
                break;
            }
        }
        Integer currentNo = inVisit == null ? null : inVisit.getQueueNo();
        String currentName = inVisit == null ? null : inVisit.getVisitorName();
        if (self.getStatus() != VisitStatus.CHECKED_IN || self.getQueueNo() == null) {
            return new Snapshot(null, currentNo, currentName);
        }
        int ahead = inVisit == null ? 0 : 1;
        boolean selfPassed = Boolean.TRUE.equals(self.getPassed());
        int selfNo = self.getQueueNo();
        for (Appointment other : periodPeers) {
            if (other.getId() != null && other.getId().equals(self.getId())) {
                continue;
            }
            if (other.getStatus() != VisitStatus.CHECKED_IN) {
                continue;
            }
            boolean otherPassed = Boolean.TRUE.equals(other.getPassed());
            int otherNo = other.getQueueNo() == null ? Integer.MAX_VALUE : other.getQueueNo();
            if (!selfPassed) {
                if (!otherPassed && otherNo < selfNo) {
                    ahead++;
                }
            } else if (!otherPassed || otherNo < selfNo) {
                ahead++;
            }
        }
        return new Snapshot(ahead, currentNo, currentName);
    }
}
