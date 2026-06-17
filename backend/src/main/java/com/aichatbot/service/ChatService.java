package com.aichatbot.service;

import com.aichatbot.tool.ToolRegistry;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.mcp.McpToolProvider;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 核心对话服务 —— 使用 LangChain4j AiServices 统一管理:
 *
 * - 内置工具 (Tool Calling):   .tools() 静态注入天气/计算器/时间，AI 自动判断调用
 * - MCP 工具 (Tool Calling):   .toolProvider() 使用 langchain4j-mcp 的 McpToolProvider
 * - RAG 知识库检索:             AI 自动判断是否需要从知识库检索
 * - 上下文工程:                每个 sessionId 维护独立 ChatMemory (滑动窗口20条)
 * - Skills:                    System Prompt 切换
 *
 * 用户无需手动勾选 RAG/工具按钮，AI 自动根据意图选择最佳方式.
 */
@Slf4j
@Service
public class ChatService {

    @Autowired
    private ChatModel chatModel;

    @Autowired
    private StreamingChatModel streamingChatModel;

    @Autowired
    private ToolRegistry toolRegistry;

    @Autowired
    private SkillService skillService;

    @Autowired
    private ContentRetriever contentRetriever;

    @Lazy
    @Autowired
    private McpToolProvider mcpToolProvider;

    private final Map<String, ChatMemory> sessionMemories = new ConcurrentHashMap<>();
    private final Map<String, String> sessionSkills = new ConcurrentHashMap<>();
    private final Map<String, List<Map<String, String>>> sessionHistories = new ConcurrentHashMap<>();

    private String getOrCreateSession(String sessionId) {
        sessionMemories.computeIfAbsent(sessionId, k -> {
            log.info("Creating new session: sessionId={}", sessionId);
            return MessageWindowChatMemory.withMaxMessages(20);
        });
        sessionHistories.computeIfAbsent(sessionId, k -> new ArrayList<>());
        return sessionId;
    }

    /**
     * 统一对话 —— AiServices 自动判断使用工具/RAG/直接回答.
     *
     * AiServices 会:
     * 1. 分析用户输入
     * 2. 自动调用合适的 @Tool (天气/计算器/时间)
     * 3. 自动从 ContentRetriever 检索知识库
     * 4. 整合工具结果和检索结果生成最终回答
     */
    public String chat(String sessionId, String message) {
        getOrCreateSession(sessionId);
        ChatMemory memory = sessionMemories.get(sessionId);
        String skillSystemMessage = sessionSkills.get(sessionId);

        String systemPrompt = skillSystemMessage != null
                ? skillSystemMessage
                : "你是一个智能AI助手。你可以：\n" +
                  "1. 使用工具查询天气、进行数学计算、查询时间日期、抓取网页内容\n" +
                  "2. 检索知识库中的文档内容来回答问题\n" +
                  "3. 直接根据你的知识回答问题\n" +
                  "请自动判断用户意图，选择最合适的方式。回答请简洁清晰，使用中文。";

        log.debug("Unified chat: sessionId={}, historySize={}, hasSkill={}",
                sessionId, memory.messages().size(), skillSystemMessage != null);

        AutoAssistant assistant = AiServices.builder(AutoAssistant.class)
                .chatModel(chatModel)
                .chatMemory(memory)
                .tools(toolRegistry.getBuiltinTools())
                .toolProvider(mcpToolProvider)
                .contentRetriever(contentRetriever)
                .systemMessageProvider(chatMemoryId -> systemPrompt)
                .build();

        long startTime = System.currentTimeMillis();
        String result = assistant.chat(message);
        long elapsed = System.currentTimeMillis() - startTime;

        log.info("Unified chat completed: sessionId={}, responseLength={}, elapsed={}ms",
                sessionId,
                result != null ? result.length() : 0,
                elapsed);

        recordHistory(sessionId, "user", message);
        recordHistory(sessionId, "assistant", result);

        return result;
    }

    /**
     * 流式对话 —— 同样使用 AiServices 自动判断工具/RAG.
     */
    public TokenStream chatStream(String sessionId, String message) {
        getOrCreateSession(sessionId);
        ChatMemory memory = sessionMemories.get(sessionId);
        String skillSystemMessage = sessionSkills.get(sessionId);

        String systemPrompt = skillSystemMessage != null
                ? skillSystemMessage
                : "你是一个智能AI助手。你可以使用工具、检索知识库、或直接回答问题。请自动判断最佳方式。使用中文回复。";

        log.debug("Starting unified stream: sessionId={}, historySize={}",
                sessionId, memory.messages().size());

        StreamingAutoAssistant assistant = AiServices.builder(StreamingAutoAssistant.class)
                .streamingChatModel(streamingChatModel)
                .chatMemory(memory)
                .tools(toolRegistry.getBuiltinTools())
                .toolProvider(mcpToolProvider)
                .contentRetriever(contentRetriever)
                .systemMessageProvider(chatMemoryId -> systemPrompt)
                .build();

        memory.add(dev.langchain4j.data.message.UserMessage.from(message));
        recordHistory(sessionId, "user", message);

        TokenStream tokenStream = assistant.chat(message);

        tokenStream.onCompleteResponse(response -> {
            String answer = response.aiMessage().text();
            log.info("Unified stream completed: sessionId={}, responseLength={}",
                    sessionId,
                    answer != null ? answer.length() : 0);
            memory.add(AiMessage.from(answer));
            recordHistory(sessionId, "assistant", answer);
        });

        return tokenStream;
    }

    public void clearHistory(String sessionId) {
        log.info("Clearing chat history: sessionId={}", sessionId);
        ChatMemory memory = sessionMemories.get(sessionId);
        if (memory != null) {
            memory.clear();
        }
        List<Map<String, String>> history = sessionHistories.get(sessionId);
        if (history != null) {
            history.clear();
        }
    }

    public List<Map<String, String>> getHistory(String sessionId) {
        List<Map<String, String>> result = new ArrayList<>();
        List<Map<String, String>> history = sessionHistories.get(sessionId);
        if (history != null) {
            result.addAll(history);
        }
        return result;
    }

    public void setSkill(String sessionId, String skillName) {
        log.info("Setting skill: sessionId={}, skillName={}", sessionId, skillName);
        String systemMessage = skillService.getSkillSystemMessage(skillName);
        sessionSkills.put(sessionId, systemMessage);
        // 清除对话记忆，让新角色设定不受旧对话上下文干扰
        ChatMemory memory = sessionMemories.get(sessionId);
        if (memory != null) {
            memory.clear();
            log.info("Cleared chat memory for skill switch: sessionId={}", sessionId);
        }
        List<Map<String, String>> history = sessionHistories.get(sessionId);
        if (history != null) {
            history.clear();
        }
    }

    public void removeSkill(String sessionId) {
        String oldSkill = sessionSkills.remove(sessionId);
        log.info("Removing skill: sessionId={}, hadSkill={}",
                sessionId, oldSkill != null);
    }

    private void recordHistory(String sessionId, String role, String content) {
        Map<String, String> entry = new LinkedHashMap<>();
        entry.put("role", role);
        entry.put("content", content);
        sessionHistories.get(sessionId).add(entry);
    }

    /**
     * AiServices 接口 —— 自动判断工具调用 + RAG 检索.
     */
    public interface AutoAssistant {
        String chat(@UserMessage String userMessage);
    }

    public interface StreamingAutoAssistant {
        TokenStream chat(@UserMessage String userMessage);
    }
}
