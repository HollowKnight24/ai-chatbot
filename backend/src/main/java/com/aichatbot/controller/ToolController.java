package com.aichatbot.controller;

import com.aichatbot.mcp.McpService;
import com.aichatbot.tool.ToolRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 工具调用接口 —— 内置 @Tool 工具 + MCP 网页抓取.
 */
@Slf4j
@RestController
@RequestMapping("/api/tools")
public class ToolController {

    @Autowired
    private ToolRegistry toolRegistry;

    @Autowired
    private McpService mcpService;

    @GetMapping("/list")
    public List<Map<String, Object>> listTools() {
        log.info("Listing available tools");
        List<Map<String, Object>> tools = toolRegistry.listTools();

        // MCP web fetch tool
        Map<String, Object> mcpFetch = new LinkedHashMap<>();
        mcpFetch.put("name", "mcp_web_fetch");
        mcpFetch.put("description", "MCP网页抓取 - 抓取指定URL的内容（自托管，无需Node.js）");
        mcpFetch.put("type", "mcp");
        mcpFetch.put("parameters", List.of(
                Map.of("name", "url", "type", "String", "description", "要抓取的URL地址，如 https://httpbin.org/json")
        ));
        tools.add(mcpFetch);

        log.debug("Returning {} tools", tools.size());
        return tools;
    }

    @PostMapping("/execute")
    public Map<String, Object> executeTool(@RequestBody Map<String, String> request) {
        String toolName = request.get("tool");
        String message = request.get("message");

        log.info("Execute tool: toolName={}", toolName);

        String result;
        if ("mcp_web_fetch".equals(toolName) || "mcp".equals(toolName)) {
            String url = request.get("url");
            if (url == null || url.isBlank()) {
                url = extractUrlFromText(message);
            }
            result = mcpService.fetchUrl(url != null ? url : "");
        } else {
            result = "请通过AI对话使用工具，AI会自动选择合适的工具。\n" +
                     "可用工具：天气查询、计算器、日期时间、MCP网页抓取";
        }

        log.info("Tool execution done: toolName={}, resultLength={}",
                toolName, result != null ? result.length() : 0);

        // Use LinkedHashMap instead of Map.of() to allow null values
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("tool", toolName);
        response.put("message", message);
        response.put("result", result);
        return response;
    }

    private String extractUrlFromText(String text) {
        if (text == null) return null;
        for (String prefix : new String[]{"https://", "http://"}) {
            int idx = text.indexOf(prefix);
            if (idx >= 0) {
                int end = idx;
                while (end < text.length() && !Character.isWhitespace(text.charAt(end))) end++;
                while (end > idx && ",.，。;；:：!！?？)）]】".indexOf(text.charAt(end - 1)) >= 0) end--;
                return text.substring(idx, end);
            }
        }
        return null;
    }

    @GetMapping("/mcp/status")
    public Map<String, Object> getMcpStatus() {
        return mcpService.getStatus();
    }
}
