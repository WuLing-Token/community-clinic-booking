package com.clinic.appointment.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;

/**
 * 统一响应的测试视图。成功时 code 为 0。
 */
public record ApiResult(int httpStatus, JsonNode body) {

    public int code() {
        JsonNode node = body.get("code");
        return node == null || node.isNull() ? -1 : node.asInt();
    }

    public String message() {
        JsonNode node = body.get("message");
        return node == null || node.isNull() ? "" : node.asText();
    }

    public JsonNode data() {
        JsonNode node = body.get("data");
        if (node == null || node.isNull()) {
            return MissingNode.getInstance();
        }
        return node;
    }

    public static ApiResult parse(int httpStatus, String text, ObjectMapper mapper) {
        if (text == null || text.isBlank()) {
            return new ApiResult(httpStatus, mapper.createObjectNode());
        }
        try {
            return new ApiResult(httpStatus, mapper.readTree(text));
        } catch (Exception ex) {
            throw new IllegalStateException("响应不是 JSON，HTTP " + httpStatus + " 正文：" + text, ex);
        }
    }
}
