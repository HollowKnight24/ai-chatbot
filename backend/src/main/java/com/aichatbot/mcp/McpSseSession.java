package com.aichatbot.mcp;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.ScheduledFuture;

/**
 * MCP SSE 会话 —— 持有 SSE 连接引用和心跳任务.
 */
@Slf4j
public class McpSseSession {
    private final String id;
    private final SseEmitter emitter;
    private volatile ScheduledFuture<?> heartbeat;

    public McpSseSession(String id, SseEmitter emitter) {
        this.id = id;
        this.emitter = emitter;
    }

    public String id() { return id; }
    public SseEmitter emitter() { return emitter; }

    public void setHeartbeat(ScheduledFuture<?> heartbeat) {
        this.heartbeat = heartbeat;
    }

    /**
     * 停止心跳任务.
     */
    public void cancelHeartbeat() {
        ScheduledFuture<?> hb = this.heartbeat;
        if (hb != null && !hb.isCancelled()) {
            hb.cancel(false);
        }
    }

    /**
     * 发送 SSE 心跳注释 (SSE comment 行，客户端忽略但不超时).
     */
    public void sendHeartbeat() {
        try {
            emitter.send(SseEmitter.event().comment("ping"));
        } catch (IOException ignored) {
            cancelHeartbeat();
        }
    }

    /**
     * 通过 SSE 发送 JSON-RPC 响应.
     */
    public void send(String jsonRpcMessage) {
        try {
            emitter.send(SseEmitter.event()
                    .name("message")
                    .data(jsonRpcMessage));
        } catch (IOException e) {
            log.error("Failed to send MCP SSE message: sessionId={}", id, e);
            try { emitter.completeWithError(e); } catch (Exception ignored) {}
        }
    }
}
