package com.clinic.appointment.service;

import com.clinic.appointment.common.BusinessException;
import com.clinic.appointment.common.Labels;
import com.clinic.appointment.domain.Department;
import com.clinic.appointment.domain.TriageRule;
import com.clinic.appointment.domain.Urgency;
import com.clinic.appointment.dto.Requests.TriageRequest;
import com.clinic.appointment.dto.Requests.TriageRuleRequest;
import com.clinic.appointment.dto.Views.RecommendationView;
import com.clinic.appointment.dto.Views.TriageRuleView;
import com.clinic.appointment.dto.Views.TriageView;
import com.clinic.appointment.repo.DepartmentRepository;
import com.clinic.appointment.repo.TriageRuleRepository;
import com.clinic.appointment.triage.TriageEngine;
import com.clinic.appointment.triage.TriageEngine.Outcome;
import com.clinic.appointment.triage.TriageEngine.Rule;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 症状分诊。打分在 {@link TriageEngine}，规则来自数据库。
 */
@Service
public class TriageService {

    private final TriageRuleRepository rules;
    private final DepartmentRepository departments;

    public TriageService(TriageRuleRepository rules, DepartmentRepository departments) {
        this.rules = rules;
        this.departments = departments;
    }

    public TriageView triage(TriageRequest request) {
        Integer age = request == null ? null : request.age();
        String sex = request == null ? null : request.sex();
        String text = request == null ? null : request.symptomText();
        List<String> tags = request == null ? List.of() : request.tags();
        Outcome outcome = run(text, tags, age, sex);
        List<RecommendationView> recommendations = new ArrayList<>();
        for (var item : outcome.recommendations()) {
            Department department = item.departmentId() == null ? null : departments.findById(item.departmentId()).orElse(null);
            if (department == null) {
                continue;
            }
            recommendations.add(new RecommendationView(department.getId(), department.getName(),
                    department.getLocation() == null ? "" : department.getLocation(), department.getRegFee(),
                    item.score(), item.confidence(), item.reason()));
        }
        return new TriageView(outcome.urgency().name(), Labels.urgency(outcome.urgency()), outcome.redFlag(),
                outcome.advice(), outcome.hits(), recommendations);
    }

    public Urgency classify(String symptomText, List<String> tags, Integer age, String sex) {
        return run(symptomText, tags, age, sex).urgency();
    }

    public List<TriageRuleView> listRules() {
        return rules.findAllByOrderByIdAsc().stream().map(this::toView).toList();
    }

    @Transactional
    public TriageRuleView createRule(TriageRuleRequest request) {
        TriageRule rule = new TriageRule();
        apply(rule, request);
        return toView(rules.save(rule));
    }

    @Transactional
    public TriageRuleView updateRule(Long id, TriageRuleRequest request) {
        TriageRule rule = rules.findById(id).orElseThrow(() -> new BusinessException("分诊规则不存在"));
        apply(rule, request);
        return toView(rule);
    }

    @Transactional
    public void deleteRule(Long id) {
        if (!rules.existsById(id)) {
            throw new BusinessException("分诊规则不存在");
        }
        rules.deleteById(id);
    }

    private Outcome run(String symptomText, List<String> tags, Integer age, String sex) {
        List<Rule> engineRules = rules.findByEnabledTrueOrderByWeightDesc().stream()
                .map(rule -> new Rule(rule.getKeyword(), rule.getDepartmentId(),
                        rule.getWeight() == null ? 0 : rule.getWeight(),
                        rule.getUrgency() == null ? Urgency.NORMAL : rule.getUrgency(),
                        Boolean.TRUE.equals(rule.getRedFlag()), rule.getMinAge(), rule.getMaxAge(),
                        rule.getSex(), Boolean.TRUE.equals(rule.getEnabled()), rule.getAdvice()))
                .toList();
        return TriageEngine.evaluate(new TriageEngine.Input(symptomText, tags == null ? List.of() : tags, age, sex), engineRules);
    }

    private void apply(TriageRule rule, TriageRuleRequest request) {
        Urgency urgency;
        try {
            urgency = Urgency.valueOf(request.urgency().trim());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("紧急程度不正确");
        }
        if (request.departmentId() != null && departments.findById(request.departmentId()).isEmpty()) {
            throw new BusinessException("科室不存在");
        }
        if (request.weight() < 0) {
            throw new BusinessException("权重不能为负数");
        }
        rule.setKeyword(request.keyword().trim());
        rule.setDepartmentId(request.departmentId());
        rule.setWeight(request.weight());
        rule.setUrgency(urgency);
        rule.setRedFlag(Boolean.TRUE.equals(request.redFlag()));
        rule.setMinAge(request.minAge());
        rule.setMaxAge(request.maxAge());
        rule.setSex(blank(request.sex()));
        rule.setEnabled(Boolean.TRUE.equals(request.enabled()));
        rule.setAdvice(blank(request.advice()));
    }

    private TriageRuleView toView(TriageRule rule) {
        String departmentName = rule.getDepartmentId() == null ? ""
                : departments.findById(rule.getDepartmentId()).map(Department::getName).orElse("");
        return new TriageRuleView(rule.getId(), rule.getKeyword(), rule.getDepartmentId(), departmentName,
                rule.getWeight(), rule.getUrgency().name(), rule.getRedFlag(), rule.getMinAge(), rule.getMaxAge(),
                rule.getSex(), rule.getEnabled(), rule.getAdvice());
    }

    private static String blank(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
