package com.aichatbot;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;

/**
 * AI Chatbot 入门学习项目 —— 涵盖提示词工程、上下文工程、RAG、工具调用、MCP、Skills。
 * 后端: SpringBoot 3 + LangChain4j | AI模型: DeepSeek (兼容OpenAI接口).
 */
@Slf4j
@SpringBootApplication
public class AiChatbotApplication {

    private final Environment environment;

    public AiChatbotApplication(Environment environment) {
        this.environment = environment;
    }

    public static void main(String[] args) {
        log.info("Starting AI Chatbot Application...");
        SpringApplication.run(AiChatbotApplication.class, args);
    }

    @EventListener(ContextRefreshedEvent.class)
    public void onReady() {
        String port = environment.getProperty("server.port", "8080");
        log.info("========================================");
        log.info("  AI Chatbot Application is ready!");
        log.info("  Port: {}", port);
        log.info("  API: http://localhost:{}/api/chat/send", port);
        log.info("========================================");
    }

    @EventListener(ContextClosedEvent.class)
    public void onShutdown() {
        log.info("AI Chatbot Application is shutting down...");
    }
}
