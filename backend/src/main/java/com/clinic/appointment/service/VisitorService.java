package com.clinic.appointment.service;

import com.clinic.appointment.common.BusinessException;
import com.clinic.appointment.common.Labels;
import com.clinic.appointment.common.VisitSets;
import com.clinic.appointment.domain.Visitor;
import com.clinic.appointment.dto.Requests.VisitorRequest;
import com.clinic.appointment.dto.Views.VisitorView;
import com.clinic.appointment.repo.AppointmentRepository;
import com.clinic.appointment.repo.NoShowRecordRepository;
import com.clinic.appointment.repo.VisitorRepository;
import com.clinic.appointment.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class VisitorService {

    private static final Set<String> RELATIONS = Set.of("本人", "父母", "子女", "配偶", "其他");

    private final VisitorRepository visitors;
    private final AppointmentRepository appointments;
    private final NoShowRecordRepository noShows;
    private final ViewAssembler assembler;

    public VisitorService(VisitorRepository visitors, AppointmentRepository appointments,
                          NoShowRecordRepository noShows, ViewAssembler assembler) {
        this.visitors = visitors;
        this.appointments = appointments;
        this.noShows = noShows;
        this.assembler = assembler;
    }

    public List<VisitorView> mine() {
        return visitors.findByUserIdOrderByIdAsc(SecurityUtils.current().userId()).stream()
                .map(this::view).toList();
    }

    @Transactional
    public VisitorView create(VisitorRequest request) {
        Visitor visitor = new Visitor();
        visitor.setUserId(SecurityUtils.current().userId());
        apply(visitor, request);
        return view(visitors.save(visitor));
    }

    @Transactional
    public VisitorView update(Long id, VisitorRequest request) {
        Visitor visitor = own(id);
        apply(visitor, request);
        return view(visitor);
    }

    @Transactional
    public void delete(Long id) {
        Visitor visitor = own(id);
        if ("本人".equals(visitor.getRelationship())) {
            long selves = visitors.findByUserIdOrderByIdAsc(visitor.getUserId()).stream()
                    .filter(row -> "本人".equals(row.getRelationship())).count();
            if (selves <= 1) {
                throw new BusinessException("不能删除唯一的本人就诊人");
            }
        }
        long unfinished = appointments.countByVisitorIdAndStatusIn(visitor.getId(), VisitSets.ACTIVE);
        if (unfinished > 0) {
            throw new BusinessException("该就诊人仍有未完成的挂号");
        }
        visitors.delete(visitor);
    }

    private Visitor own(Long id) {
        return visitors.findByIdAndUserId(id, SecurityUtils.current().userId())
                .orElseThrow(() -> new BusinessException("就诊人不存在"));
    }

    private void apply(Visitor visitor, VisitorRequest request) {
        if (!RELATIONS.contains(request.relationship())) {
            throw new BusinessException("关系只能是本人、父母、子女、配偶或其他");
        }
        if (request.age() != null && (request.age() < 0 || request.age() > 120)) {
            throw new BusinessException("年龄不正确");
        }
        visitor.setName(request.name().trim());
        visitor.setRelationship(request.relationship());
        visitor.setSex(blank(request.sex()));
        visitor.setAge(request.age());
        visitor.setPhone(blank(request.phone()));
        visitor.setIdCard(blank(request.idCard()));
        visitor.setChronicFlag(Boolean.TRUE.equals(request.chronicFlag()));
        visitor.setChronicTags(Boolean.TRUE.equals(request.chronicFlag()) ? Labels.joinTags(request.chronicTags()) : null);
        visitor.setChronicNote(blank(request.chronicNote()));
    }

    private VisitorView view(Visitor visitor) {
        return assembler.visitor(visitor, noShows.countByVisitorId(visitor.getId()));
    }

    private static String blank(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
