package com.aichatbot.controller;

import com.aichatbot.service.ChatService;
import dev.langchain4j.service.TokenStream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 对话接口 —— 使用 AiServices 自动判断:
 * - 工具调用 (天气/计算器/时间)
 * - RAG 知识库检索
 * - 直接对话
 *
 * AI 自动根据用户输入选择最佳方式，无需手动勾选.
 */
@Slf4j
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    @Autowired
    private ChatService chatService;

    @PostMapping("/send")
    public Map<String, Object> sendMessage(@RequestBody Map<String, String> request) {
        String sessionId = request.getOrDefault("sessionId", UUID.randomUUID().toString());
        String message = request.get("message");

        log.info("Chat request: sessionId={}, message={}",
                sessionId,
                message != null ? message.substring(0, Math.min(50, message.length())) : null);

        // AiServices auto-decides: tools, RAG, or direct chat
        String response = chatService.chat(sessionId, message);

        log.info("Chat response: sessionId={}, responseLength={}", sessionId,
                response != null ? response.length() : 0);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("sessionId", sessionId);
        result.put("message", message);
        result.put("response", response);
        return result;
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamMessage(@RequestBody Map<String, String> request) {
        String sessionId = request.getOrDefault("sessionId", UUID.randomUUID().toString());
        String message = request.get("message");

        log.info("Stream chat: sessionId={}, message={}",
                sessionId,
                message != null ? message.substring(0, Math.min(50, message.length())) : null);

        SseEmitter emitter = new SseEmitter(60000L);

        TokenStream tokenStream = chatService.chatStream(sessionId, message);
        tokenStream.onPartialResponse(token -> {
            try {
                emitter.send(SseEmitter.event().name("token").data(token));
            } catch (IOException e) {
                log.error("SSE send error: sessionId={}", sessionId, e);
                emitter.completeWithError(e);
            }
        });
        tokenStream.onCompleteResponse(response -> {
            try {
                log.info("Stream completed: sessionId={}, responseLength={}",
                        sessionId,
                        response.aiMessage().text() != null ? response.aiMessage().text().length() : 0);
                emitter.send(SseEmitter.event().name("done")
                        .data(Map.of("sessionId", sessionId)));
                emitter.complete();
            } catch (IOException e) {
                log.error("SSE complete error: sessionId={}", sessionId, e);
                emitter.completeWithError(e);
            }
        });
        tokenStream.onError(error -> {
            log.error("Stream error: sessionId={}", sessionId, error);
            emitter.completeWithError(error);
        });
        tokenStream.start();

        return emitter;
    }

    @GetMapping("/history")
    public List<Map<String, String>> getHistory(@RequestParam String sessionId) {
        log.info("Get chat history: sessionId={}", sessionId);
        return chatService.getHistory(sessionId);
    }

    @DeleteMapping("/history")
    public Map<String, String> clearHistory(@RequestParam String sessionId) {
        log.info("Clear chat history: sessionId={}", sessionId);
        chatService.clearHistory(sessionId);
        return Map.of("status", "ok", "message", "对话历史已清除");
    }
}
