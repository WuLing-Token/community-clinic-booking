package com.clinic.appointment.triage;

import com.clinic.appointment.domain.Urgency;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 轻量症状分诊：按关键词权重给科室打分，急症词直接抬到急症级别。
 * 规则由调用方传入，方便单测，也方便管理员改库。
 */
public final class TriageEngine {

    private TriageEngine() {
    }

    public static Outcome evaluate(Input input, List<Rule> rules) {
        String text = ((input.symptomText() == null ? "" : input.symptomText()) + " "
                + String.join(" ", input.tags() == null ? List.of() : input.tags())).toLowerCase(Locale.ROOT);

        Map<Long, Acc> scores = new HashMap<>();
        Urgency urgency = Urgency.NORMAL;
        boolean red = false;
        List<String> redAdvice = new ArrayList<>();
        Set<String> hits = new LinkedHashSet<>();
        int total = 0;

        for (Rule rule : rules) {
            if (!rule.enabled() || rule.keyword() == null || rule.keyword().isBlank()) {
                continue;
            }
            if (rule.minAge() != null && (input.age() == null || input.age() < rule.minAge())) {
                continue;
            }
            if (rule.maxAge() != null && (input.age() == null || input.age() > rule.maxAge())) {
                continue;
            }
            if (rule.sex() != null && !rule.sex().isBlank()
                    && input.sex() != null && !input.sex().isBlank()
                    && !rule.sex().equals(input.sex())) {
                continue;
            }
            if (!text.contains(rule.keyword().toLowerCase(Locale.ROOT))) {
                continue;
            }
            hits.add(rule.keyword());
            urgency = urgency.higher(rule.urgency() == null ? Urgency.NORMAL : rule.urgency());
            if (rule.redFlag()) {
                red = true;
                if (rule.advice() != null && !rule.advice().isBlank()) {
                    redAdvice.add(rule.advice());
                }
            }
            if (rule.departmentId() != null) {
                Acc acc = scores.computeIfAbsent(rule.departmentId(), id -> new Acc());
                acc.score += Math.max(rule.weight(), 0);
                acc.keywords.add(rule.keyword());
                total += Math.max(rule.weight(), 0);
            }
        }

        final int totalScore = total;
        final boolean redFlag = red;
        final int topScore = scores.values().stream().mapToInt(a -> a.score).max().orElse(0);
        List<Recommendation> recommendations = scores.entrySet().stream()
                .sorted(Map.Entry.<Long, Acc>comparingByValue(Comparator.comparingInt((Acc a) -> a.score).reversed()))
                .limit(3)
                .map(e -> {
                    int confidence = totalScore == 0 ? 0 : (int) Math.round(100.0 * e.getValue().score / totalScore);
                    confidence = Math.min(confidence, 97);
                    if (redFlag && e.getValue().score == topScore) {
                        confidence = Math.max(confidence, 90);
                    }
                    return new Recommendation(e.getKey(), e.getValue().score, confidence,
                            "匹配症状：" + String.join("、", e.getValue().keywords));
                })
                .toList();

        String advice;
        if (red) {
            advice = redAdvice.isEmpty()
                    ? "急症建议立即就医。请尽快前往急诊，不要只依赖线上预约。"
                    : redAdvice.get(0);
        } else if (urgency == Urgency.PRIORITY) {
            advice = "症状需要尽快面诊，建议优先选择今天仍有余号的班次。";
        } else if (recommendations.isEmpty()) {
            advice = "描述较少，建议先挂全科，由医生再分诊。";
        } else {
            advice = "建议按推荐科室预约。就诊当天请提前签到候诊。";
        }
        return new Outcome(urgency, red, advice, List.copyOf(hits), recommendations);
    }

    public record Input(String symptomText, List<String> tags, Integer age, String sex) {
    }

    public record Rule(String keyword, Long departmentId, int weight, Urgency urgency, boolean redFlag,
                       Integer minAge, Integer maxAge, String sex, boolean enabled, String advice) {
    }

    public record Recommendation(Long departmentId, int score, int confidence, String reason) {
    }

    public record Outcome(Urgency urgency, boolean redFlag, String advice, List<String> hits,
                          List<Recommendation> recommendations) {
    }

    private static final class Acc {
        private int score;
        private final List<String> keywords = new ArrayList<>();
    }
}
