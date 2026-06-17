package com.aichatbot.tool;

import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 日期时间工具 —— 支持指定时区查询，默认使用 Asia/Shanghai.
 * 通过 @Tool 注解注册，参数由 AI 根据用户意图自动填充.
 */
@Slf4j
@Component
public class DateTimeTool {

    @Tool("获取当前日期和时间。参数 timezone 为时区ID（可选），如 Asia/Shanghai, America/New_York, Europe/London。默认使用 Asia/Shanghai。")
    public String getCurrentDateTime(String timezone) {
        log.info("DateTime tool invoked: timezone={}", timezone != null ? timezone : "default");

        try {
            ZoneId zoneId;
            if (timezone == null || timezone.isBlank()) {
                zoneId = ZoneId.of("Asia/Shanghai");
                log.debug("Using default timezone: Asia/Shanghai");
            } else {
                try {
                    zoneId = ZoneId.of(timezone.trim());
                } catch (Exception e) {
                    log.warn("Invalid timezone requested: {}", timezone);
                    return "时区 '" + timezone + "' 无效。可用时区示例：Asia/Shanghai, Asia/Tokyo, America/New_York, Europe/London, Europe/Paris";
                }
            }

            ZonedDateTime now = ZonedDateTime.now(zoneId);
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy年MM月dd日 EEEE HH:mm:ss z");

            StringBuilder result = new StringBuilder();
            result.append("📅 当前时间信息：\n\n");
            result.append("日期时间: ").append(now.format(formatter)).append("\n");
            result.append("时区: ").append(zoneId).append("\n");
            result.append("星期: ").append(now.getDayOfWeek()).append("\n");
            result.append("一年中的第 ").append(now.getDayOfYear()).append(" 天\n");
            result.append("是否夏令时: ").append(zoneId.getRules().isDaylightSavings(now.toInstant()) ? "是" : "否").append("\n");

            log.info("DateTime tool completed: timezone={}", zoneId);
            return result.toString();
        } catch (Exception e) {
            log.error("DateTime tool failed: timezone={}", timezone, e);
            return "获取时间失败：" + e.getMessage();
        }
    }
}
