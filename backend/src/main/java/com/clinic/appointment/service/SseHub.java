package com.clinic.appointment.service;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 按用户登记 SSE 连接。事件名与契约一致：ping、message、queue。
 */
@Component
public class SseHub {

    private static final long TIMEOUT_MS = 30L * 60L * 1000L;

    private final Map<Long, CopyOnWriteArrayList<SseEmitter>> sinks = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long userId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        sinks.computeIfAbsent(userId, id -> new CopyOnWriteArrayList<>()).add(emitter);
        Runnable detach = () -> detach(userId, emitter);
        emitter.onCompletion(detach);
        emitter.onTimeout(detach);
        emitter.onError(error -> detach.run());
        send(emitter, "ping", Map.of("ok", true));
        return emitter;
    }

    public void pushMessage(Long userId, Object payload) {
        sendAll(userId, "message", payload);
    }

    public void pushQueue(Collection<Long> userIds, Long doctorId, LocalDate workDate) {
        Map<String, Object> payload = Map.of("doctorId", doctorId, "workDate", workDate.toString());
        for (Long userId : userIds) {
            if (userId != null) {
                sendAll(userId, "queue", payload);
            }
        }
    }

    private void sendAll(Long userId, String name, Object payload) {
        List<SseEmitter> emitters = sinks.get(userId);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : emitters) {
            try {
                send(emitter, name, payload);
            } catch (RuntimeException ex) {
                detach(userId, emitter);
            }
        }
    }

    private void send(SseEmitter emitter, String name, Object payload) {
        try {
            emitter.send(SseEmitter.event().name(name).data(payload, MediaType.APPLICATION_JSON));
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void detach(Long userId, SseEmitter emitter) {
        CopyOnWriteArrayList<SseEmitter> list = sinks.get(userId);
        if (list == null) {
            return;
        }
        list.remove(emitter);
        if (list.isEmpty()) {
            sinks.remove(userId, list);
        }
    }
}
