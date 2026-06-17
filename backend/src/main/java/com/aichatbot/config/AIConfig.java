package com.aichatbot.config;

import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * AI模型配置 —— DeepSeek 兼容 OpenAI 接口，通过 baseUrl 指向 DeepSeek API 地址.
 * 同时注册普通 ChatModel 和 StreamingChatModel，分别用于同步和流式对话.
 */
@Slf4j
@Configuration
public class AIConfig {

    @Value("${langchain4j.open-ai.chat-model.base-url}")
    private String baseUrl;

    @Value("${langchain4j.open-ai.chat-model.api-key}")
    private String apiKey;

    @Value("${langchain4j.open-ai.chat-model.model-name}")
    private String modelName;

    @Value("${langchain4j.open-ai.chat-model.max-tokens}")
    private int maxTokens;

    @Value("${langchain4j.open-ai.chat-model.temperature}")
    private double temperature;

    @Bean
    public ChatModel chatModel() {
        log.info("Initializing ChatModel: baseUrl={}, model={}, maxTokens={}, temperature={}",
                baseUrl, modelName, maxTokens, temperature);
        return OpenAiChatModel.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey)
                .modelName(modelName)
                .maxTokens(maxTokens)
                .temperature(temperature)
                .build();
    }

    @Bean
    public StreamingChatModel streamingChatModel() {
        log.info("Initializing StreamingChatModel: baseUrl={}, model={}, maxTokens={}, temperature={}",
                baseUrl, modelName, maxTokens, temperature);
        return OpenAiStreamingChatModel.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey)
                .modelName(modelName)
                .maxTokens(maxTokens)
                .temperature(temperature)
                .build();
    }

    @Bean
    public ChatMemory chatMemory() {
        log.info("Initializing ChatMemory with maxMessages=20");
        return MessageWindowChatMemory.withMaxMessages(20);
    }
}
