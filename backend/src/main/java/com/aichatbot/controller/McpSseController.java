package com.aichatbot.controller;

import com.aichatbot.mcp.McpSseSession;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * MCP SSE 端点 —— 通过 Server-Sent Events 提供 MCP JSON-RPC 服务.
 *
 * 协议流程:
 * 1. GET  /api/mcp/sse              → 建立 SSE 连接，返回 sessionId
 * 2. POST /api/mcp/message          → 发送 JSON-RPC 请求
 * 3. SSE stream                     → 接收 JSON-RPC 响应
 *
 * 提供工具: web_fetch (免费网页抓取)
 * 完全自托管，无需 Node.js / 外部 MCP Server.
 */
@Slf4j
@RestController
@RequestMapping("/api/mcp")
public class McpSseController {

    private final ObjectMapper mapper = new ObjectMapper();
    private final ConcurrentHashMap<String, McpSseSession> sessions = new ConcurrentHashMap<>();
    private final ScheduledExecutorService heartbeatExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "mcp-sse-heartbeat");
        t.setDaemon(true);
        return t;
    });

    /**
     * 建立 SSE 连接.
     */
    @GetMapping(value = "/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter connect() {
        String sessionId = UUID.randomUUID().toString();
        SseEmitter emitter = new SseEmitter(0L); // no timeout

        McpSseSession session = new McpSseSession(sessionId, emitter);
        sessions.put(sessionId, session);

        // 心跳保活：每15秒发送 SSE comment，防止 OkHttp 读超时断开
        session.setHeartbeat(heartbeatExecutor.scheduleAtFixedRate(
                session::sendHeartbeat, 15, 15, TimeUnit.SECONDS));

        // Send endpoint event with the message URL
        try {
            emitter.send(SseEmitter.event()
                    .name("endpoint")
                    .data("/api/mcp/message?sessionId=" + sessionId));
            log.info("MCP SSE client connected: sessionId={}", sessionId);
        } catch (Exception e) {
            log.error("Failed to send endpoint event: sessionId={}", sessionId, e);
            cleanup(sessionId);
            return emitter;
        }

        emitter.onCompletion(() -> cleanup(sessionId));
        emitter.onTimeout(() -> cleanup(sessionId));
        emitter.onError(e -> cleanup(sessionId));

        return emitter;
    }

    private void cleanup(String sessionId) {
        McpSseSession session = sessions.remove(sessionId);
        if (session != null) {
            session.cancelHeartbeat();
            log.info("MCP SSE session cleaned up: sessionId={}", sessionId);
        }
    }

    /**
     * 接收 JSON-RPC 消息并处理.
     */
    @PostMapping("/message")
    public void handleMessage(@RequestParam String sessionId, @RequestBody String body) {
        McpSseSession session = sessions.get(sessionId);
        if (session == null) {
            log.warn("MCP message for unknown session: sessionId={}", sessionId);
            return;
        }

        try {
            JsonNode request = mapper.readTree(body);
            String method = request.has("method") ? request.get("method").asText() : "";
            String id = request.has("id") ? request.get("id").asText() : null;

            log.info("MCP SSE request: sessionId={}, method={}, id={}", sessionId, method, id);

            String response = switch (method) {
                case "initialize" -> handleInitialize(id);
                case "tools/list" -> handleToolsList(id);
                case "tools/call" -> handleToolsCall(request, id);
                case "notifications/initialized" -> null;
                default -> buildError(id, -32601, "Method not found: " + method);
            };

            if (response != null) {
                session.send(response);
            }
        } catch (Exception e) {
            log.error("MCP SSE error: sessionId={}", sessionId, e);
            String error = buildError(null, -32700, "Parse error: " + e.getMessage());
            session.send(error);
        }
    }

    @GetMapping("/status")
    public Map<String, Object> getStatus() {
        return Map.of(
                "connected", true,
                "server", "ai-chatbot-mcp-sse",
                "version", "1.0.0",
                "transport", "SSE (Server-Sent Events)",
                "nodejsRequired", false,
                "description", "自托管MCP SSE服务 - 网页抓取工具",
                "activeSessions", sessions.size(),
                "endpoint", "/api/mcp/sse"
        );
    }

    @PreDestroy
    public void destroy() {
        heartbeatExecutor.shutdown();
        sessions.values().forEach(s -> {
            s.cancelHeartbeat();
            try { s.emitter().complete(); } catch (Exception ignored) {}
        });
        sessions.clear();
    }

    // ---- JSON-RPC Handlers ----

    private String handleInitialize(String id) {
        try {
            ObjectNode result = mapper.createObjectNode();
            result.put("protocolVersion", "2024-11-05");

            ObjectNode capabilities = mapper.createObjectNode();
            ObjectNode tools = mapper.createObjectNode();
            tools.put("listChanged", false);
            capabilities.set("tools", tools);
            result.set("capabilities", capabilities);

            ObjectNode serverInfo = mapper.createObjectNode();
            serverInfo.put("name", "ai-chatbot-mcp-sse");
            serverInfo.put("version", "1.0.0");
            result.set("serverInfo", serverInfo);

            return buildSuccess(id, result);
        } catch (Exception e) {
            return buildError(id, -32603, "Initialize failed: " + e.getMessage());
        }
    }

    private String handleToolsList(String id) {
        try {
            ArrayNode toolsArray = mapper.createArrayNode();

            ObjectNode webFetch = mapper.createObjectNode();
            webFetch.put("name", "web_fetch");
            webFetch.put("description", "抓取指定URL的网页内容。免费，无需API Key。");
            ObjectNode inputSchema = mapper.createObjectNode();
            inputSchema.put("type", "object");
            ObjectNode props = mapper.createObjectNode();
            ObjectNode urlProp = mapper.createObjectNode();
            urlProp.put("type", "string");
            urlProp.put("description", "要抓取的URL地址");
            props.set("url", urlProp);
            inputSchema.set("properties", props);
            ArrayNode required = mapper.createArrayNode();
            required.add("url");
            inputSchema.set("required", required);
            webFetch.set("inputSchema", inputSchema);
            toolsArray.add(webFetch);

            ObjectNode result = mapper.createObjectNode();
            result.set("tools", toolsArray);
            return buildSuccess(id, result);
        } catch (Exception e) {
            return buildError(id, -32603, "tools/list failed: " + e.getMessage());
        }
    }

    private String handleToolsCall(JsonNode request, String id) {
        try {
            JsonNode params = request.get("params");
            String toolName = params != null && params.has("name") ? params.get("name").asText() : "";
            JsonNode args = params != null ? params.get("arguments") : null;

            String toolResult;
            if ("web_fetch".equals(toolName)) {
                String url = args != null && args.has("url") ? args.get("url").asText() : "";
                toolResult = executeWebFetch(url);
            } else {
                toolResult = "未知工具: " + toolName;
            }

            ObjectNode result = mapper.createObjectNode();
            ArrayNode content = mapper.createArrayNode();
            ObjectNode textContent = mapper.createObjectNode();
            textContent.put("type", "text");
            textContent.put("text", toolResult);
            content.add(textContent);
            result.set("content", content);

            return buildSuccess(id, result);
        } catch (Exception e) {
            return buildError(id, -32603, "Tool call failed: " + e.getMessage());
        }
    }

    // ---- Tool Implementation ----

    private String executeWebFetch(String url) {
        if (url == null || url.isBlank()) {
            return "错误: 请提供要抓取的URL地址";
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://" + url;
        }
        log.info("MCP SSE web_fetch: url={}", url);
        try {
            URL target = new URL(url);
            HttpURLConnection conn = (HttpURLConnection) target.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "AI-Chatbot-MCP-SSE/1.0");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setInstanceFollowRedirects(true);

            int status = conn.getResponseCode();
            String contentType = conn.getContentType();
            java.io.InputStream is = (status >= 200 && status < 400)
                    ? conn.getInputStream() : conn.getErrorStream();

            StringBuilder body = new StringBuilder();
            if (is != null) {
                try (BufferedReader r = new BufferedReader(
                        new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    String line;
                    int chars = 0;
                    while ((line = r.readLine()) != null && chars < 3000) {
                        body.append(line).append("\n");
                        chars += line.length() + 1;
                    }
                }
            }

            return String.format(
                    "=== MCP SSE 网页抓取 ===\nURL: %s\nHTTP状态码: %d\nContent-Type: %s\n\n--- 内容 ---\n%s",
                    url, status, contentType != null ? contentType : "unknown", body
            );
        } catch (Exception e) {
            log.error("MCP SSE web_fetch failed: url={}", url, e);
            return "抓取失败: " + e.getClass().getSimpleName() + " - " + e.getMessage();
        }
    }

    // ---- JSON-RPC Helpers ----

    private String buildSuccess(String id, JsonNode result) {
        try {
            ObjectNode resp = mapper.createObjectNode();
            resp.put("jsonrpc", "2.0");
            if (id != null) resp.put("id", id);
            resp.set("result", result);
            return mapper.writeValueAsString(resp);
        } catch (Exception e) {
            return "{\"jsonrpc\":\"2.0\",\"error\":{\"code\":-32603,\"message\":\"Internal error\"}}";
        }
    }

    private String buildError(String id, int code, String message) {
        try {
            ObjectNode resp = mapper.createObjectNode();
            resp.put("jsonrpc", "2.0");
            if (id != null) resp.put("id", id);
            ObjectNode err = mapper.createObjectNode();
            err.put("code", code);
            err.put("message", message);
            resp.set("error", err);
            return mapper.writeValueAsString(resp);
        } catch (Exception e) {
            return "{\"jsonrpc\":\"2.0\",\"error\":{\"code\":-32603,\"message\":\"Fatal\"}}";
        }
    }
}
