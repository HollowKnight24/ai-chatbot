package com.aichatbot.tool;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 工具注册中心.
 *
 * - 内置工具（天气/计算器/时间）通过 .tools() 静态注入 AiServices
 * - MCP 网页抓取通过 langchain4j-mcp 的 McpToolProvider 动态注入
 */
@Slf4j
@Component
public class ToolRegistry {

    @Autowired
    private WeatherTool weatherTool;

    @Autowired
    private CalculatorTool calculatorTool;

    @Autowired
    private DateTimeTool dateTimeTool;

    /**
     * 内置工具列表 —— 天气、计算器、时间，供 AiServices .tools() 静态注入.
     */
    public List<Object> getBuiltinTools() {
        List<Object> tools = new ArrayList<>();
        tools.add(weatherTool);
        tools.add(calculatorTool);
        tools.add(dateTimeTool);
        return tools;
    }

    public List<Map<String, Object>> listTools() {
        List<Map<String, Object>> result = new ArrayList<>();

        Map<String, Object> weather = new LinkedHashMap<>();
        weather.put("name", "getWeather");
        weather.put("description", "查询指定城市的天气信息（免费wttr.in API）");
        weather.put("parameters", List.of(
                Map.of("name", "city", "type", "String", "description", "城市名称")
        ));
        result.add(weather);

        Map<String, Object> calculator = new LinkedHashMap<>();
        calculator.put("name", "calculate");
        calculator.put("description", "执行数学计算表达式");
        calculator.put("parameters", List.of(
                Map.of("name", "expression", "type", "String", "description", "数学表达式")
        ));
        result.add(calculator);

        Map<String, Object> dateTime = new LinkedHashMap<>();
        dateTime.put("name", "getCurrentDateTime");
        dateTime.put("description", "获取当前日期和时间，支持指定时区");
        dateTime.put("parameters", List.of(
                Map.of("name", "timezone", "type", "String", "description", "时区，默认 Asia/Shanghai")
        ));
        result.add(dateTime);

        Map<String, Object> mcpFetch = new LinkedHashMap<>();
        mcpFetch.put("name", "web_fetch");
        mcpFetch.put("description", "MCP网页抓取 - LangChain4j McpToolProvider 动态调用，SSE远程连接");
        mcpFetch.put("parameters", List.of(
                Map.of("name", "url", "type", "String", "description", "网页URL地址")
        ));
        result.add(mcpFetch);

        log.debug("Listed {} available tools", result.size());
        return result;
    }
}
