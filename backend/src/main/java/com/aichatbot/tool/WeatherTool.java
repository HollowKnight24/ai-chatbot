package com.aichatbot.tool;

import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 天气查询工具 —— 使用 wttr.in 免费 API，无需 API Key.
 * 通过 @Tool 注解注册到 LangChain4j，AI 会自动判断何时调用.
 * JSON 解析为手动实现，避免引入额外依赖.
 */
@Slf4j
@Component
public class WeatherTool {

    @Tool("查询指定城市的天气信息。参数 city 为城市名称（支持中文或英文），如 Beijing, Tokyo, 北京")
    public String getWeather(String city) {
        log.info("Weather tool invoked: city={}", city);
        try {
            String encodedCity = URLEncoder.encode(city, StandardCharsets.UTF_8);
            String urlStr = "https://wttr.in/" + encodedCity + "?format=j1&lang=zh";

            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "AI-Chatbot/1.0");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            reader.close();

            String json = response.toString();
            String result = parseWeatherResult(json, city);
            log.info("Weather tool completed: city={}, resultLength={}", city, result.length());
            return result;
        } catch (Exception e) {
            log.error("Failed to get weather for city: {}", city, e);
            return "抱歉，查询天气信息失败：" + e.getMessage() + "。请检查城市名称是否正确。";
        }
    }

    private String parseWeatherResult(String json, String city) {
        StringBuilder result = new StringBuilder();
        result.append("📍 ").append(city).append(" 天气信息：\n\n");

        try {
            // Simple JSON parsing without extra dependencies
            String currentCondition = extractJsonValue(json, "temp_C");
            String humidity = extractJsonValue(json, "humidity");
            String windSpeed = extractJsonValue(json, "windspeedKmph");
            String windDir = extractJsonValue(json, "winddir16Point");
            String visibility = extractJsonValue(json, "visibility");
            String feelsLike = extractJsonValue(json, "FeelsLikeC");
            String weatherDesc = extractJsonArrayFirstValue(json, "weatherDesc", "value");

            if (!currentCondition.isEmpty()) {
                result.append("🌡 当前温度: ").append(currentCondition).append("°C\n");
            }
            if (!feelsLike.isEmpty()) {
                result.append("🌡 体感温度: ").append(feelsLike).append("°C\n");
            }
            if (!weatherDesc.isEmpty()) {
                result.append("☁ 天气状况: ").append(weatherDesc).append("\n");
            }
            if (!humidity.isEmpty()) {
                result.append("💧 湿度: ").append(humidity).append("%\n");
            }
            if (!windSpeed.isEmpty()) {
                result.append("🌬 风速: ").append(windSpeed).append(" km/h");
                if (!windDir.isEmpty()) {
                    result.append(" (").append(windDir).append(")");
                }
                result.append("\n");
            }
            if (!visibility.isEmpty()) {
                result.append("👁 能见度: ").append(visibility).append(" km\n");
            }
        } catch (Exception e) {
            log.warn("Failed to parse weather JSON", e);
        }

        if (result.toString().equals("📍 " + city + " 天气信息：\n\n")) {
            result.append("未能解析到天气数据，请稍后重试。");
        }

        result.append("\n数据来源: wttr.in (免费天气服务)");
        return result.toString();
    }

    private String extractJsonValue(String json, String key) {
        int keyIndex = json.indexOf("\"" + key + "\"");
        if (keyIndex == -1) return "";
        int colonIndex = json.indexOf(":", keyIndex);
        if (colonIndex == -1) return "";
        int startIndex = json.indexOf("\"", colonIndex);
        if (startIndex == -1) {
            // Try numeric value
            startIndex = colonIndex + 1;
            int endIndex = json.indexOf(",", startIndex);
            if (endIndex == -1) endIndex = json.indexOf("}", startIndex);
            if (endIndex == -1) return "";
            return json.substring(startIndex, endIndex).trim();
        }
        int endIndex = json.indexOf("\"", startIndex + 1);
        if (endIndex == -1) return "";
        return json.substring(startIndex + 1, endIndex);
    }

    private String extractJsonArrayFirstValue(String json, String arrayName, String fieldName) {
        int arrayIndex = json.indexOf("\"" + arrayName + "\"");
        if (arrayIndex == -1) return "";
        int bracketIndex = json.indexOf("[", arrayIndex);
        if (bracketIndex == -1) return "";
        int fieldIndex = json.indexOf("\"" + fieldName + "\"", bracketIndex);
        if (fieldIndex == -1) return "";
        return extractJsonValue(json.substring(bracketIndex), fieldName);
    }
}
