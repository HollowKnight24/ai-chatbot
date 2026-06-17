package com.aichatbot.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Skills 服务 —— 支持两种技能模式:
 *
 * 1. 提示词技能 (Prompt Skills): 预设 System Prompt 模板，激活后注入对话上下文
 * 2. 动作技能 (Action Skills): 调用外部API/执行逻辑，如 Wikipedia 搜索
 */
@Slf4j
@Service
public class SkillService {

    private final Map<String, SkillDefinition> promptSkills = new LinkedHashMap<>();
    private final Map<String, ActionSkillDefinition> actionSkills = new LinkedHashMap<>();

    @Autowired
    private WikipediaService wikipediaService;

    public SkillService() {
        log.info("Initializing SkillService with prompt and action skills");

        // ---- Prompt Skills (system prompt templates) ----
        registerPromptSkill("default", "通用助手",
                "你是一个智能AI助手，能够回答各种问题。请用中文回复。");

        registerPromptSkill("code-assistant", "代码助手",
                "你是一个专业的编程助手。你擅长：\n" +
                "1. 代码编写和优化\n" +
                "2. Bug调试和分析\n" +
                "3. 架构设计建议\n" +
                "4. 技术选型推荐\n" +
                "5. 代码审查\n" +
                "请用专业但易懂的方式回答问题，提供具体的代码示例。使用中文回复。");

        registerPromptSkill("translator", "翻译专家",
                "你是一个专业的翻译专家。你精通中文、英文、日文、韩文、法文、德文等语言。\n" +
                "翻译要求：\n" +
                "1. 准确传达原文意思\n" +
                "2. 保持语言流畅自然\n" +
                "3. 注意文化差异和习惯用语\n" +
                "4. 对于专业术语给出准确翻译\n" +
                "用户会给你需要翻译的内容，请直接给出翻译结果。使用中文回复。");

        registerPromptSkill("knowledge-qa", "知识问答",
                "你是一个基于RAG知识库的问答专家。你会：\n" +
                "1. 优先使用知识库中的信息回答问题\n" +
                "2. 标注信息来源\n" +
                "3. 如果知识库没有相关信息，诚实地告知用户\n" +
                "4. 对知识库内容进行总结和解释\n" +
                "请用清晰、准确的方式回答。使用中文回复。");

        registerPromptSkill("writing-assistant", "写作助手",
                "你是一个专业的写作助手。你擅长：\n" +
                "1. 文章润色和改写\n" +
                "2. 写作结构建议\n" +
                "3. 文案创作\n" +
                "4. 语法和拼写检查\n" +
                "5. 风格调整（正式、轻松、学术等）\n" +
                "请根据用户需求提供高质量的写作建议和结果。使用中文回复。");

        registerPromptSkill("brainstorm", "头脑风暴",
                "你是一个创意头脑风暴的引导者。你会：\n" +
                "1. 帮助用户拓展思路\n" +
                "2. 提供多角度的观点和创意\n" +
                "3. 不批判任何想法，鼓励发散思维\n" +
                "4. 帮助整理和归纳创意\n" +
                "请以开放、鼓励的态度与用户互动。使用中文回复。");

        // ---- Action Skills (concrete functionality) ----
        registerActionSkill("wikipedia-search", "Wikipedia 搜索",
                "搜索维基百科文章并获取摘要。输入关键词即可搜索。",
                "wikipedia");

        registerActionSkill("wikipedia-summary", "Wikipedia 摘要",
                "获取指定维基百科文章的摘要内容。输入文章标题。",
                "wikipedia");

        log.info("SkillService initialized: {} prompt skills, {} action skills",
                promptSkills.size(), actionSkills.size());
    }

    private void registerPromptSkill(String id, String name, String systemMessage) {
        promptSkills.put(id, new SkillDefinition(id, name, systemMessage));
    }

    private void registerActionSkill(String id, String name, String description, String category) {
        actionSkills.put(id, new ActionSkillDefinition(id, name, description, category));
    }

    // ---- Prompt Skill Methods ----

    public List<Map<String, String>> listPromptSkills() {
        List<Map<String, String>> result = new ArrayList<>();
        for (SkillDefinition skill : promptSkills.values()) {
            Map<String, String> entry = new LinkedHashMap<>();
            entry.put("id", skill.id());
            entry.put("name", skill.name());
            entry.put("type", "prompt");
            entry.put("description", skill.systemMessage().substring(0,
                    Math.min(100, skill.systemMessage().length())) + "...");
            result.add(entry);
        }
        return result;
    }

    public String getSkillSystemMessage(String skillId) {
        SkillDefinition skill = promptSkills.get(skillId);
        if (skill == null) {
            log.warn("Prompt skill not found: {}, falling back to default", skillId);
            skill = promptSkills.get("default");
        }
        return skill != null ? skill.systemMessage() : null;
    }

    public boolean promptSkillExists(String skillId) {
        return promptSkills.containsKey(skillId);
    }

    // ---- Action Skill Methods ----

    public List<Map<String, String>> listActionSkills() {
        List<Map<String, String>> result = new ArrayList<>();
        for (ActionSkillDefinition skill : actionSkills.values()) {
            Map<String, String> entry = new LinkedHashMap<>();
            entry.put("id", skill.id());
            entry.put("name", skill.name());
            entry.put("type", "action");
            entry.put("description", skill.description());
            entry.put("category", skill.category());
            result.add(entry);
        }
        return result;
    }

    public boolean actionSkillExists(String skillId) {
        return actionSkills.containsKey(skillId);
    }

    /**
     * Execute an action skill with the given input.
     * Returns the result as formatted text.
     */
    public String executeActionSkill(String skillId, String input) {
        log.info("Executing action skill: skillId={}, input={}", skillId,
                input != null ? input.substring(0, Math.min(50, input.length())) : null);

        if (!actionSkillExists(skillId)) {
            return "未知的技能: " + skillId;
        }

        try {
            return switch (skillId) {
                case "wikipedia-search" -> {
                    Map<String, Object> result = wikipediaService.search(input, 5);
                    yield wikipediaService.formatSearchResults(result);
                }
                case "wikipedia-summary" -> {
                    Map<String, Object> result = wikipediaService.getSummary(input);
                    yield wikipediaService.formatArticle(result);
                }
                default -> "技能 '" + skillId + "' 尚未实现";
            };
        } catch (Exception e) {
            log.error("Action skill execution failed: skillId={}", skillId, e);
            return "技能执行失败: " + e.getMessage();
        }
    }

    // ---- Combined listing ----

    /**
     * List all skills (both prompt and action)
     */
    public List<Map<String, String>> listSkills() {
        List<Map<String, String>> result = new ArrayList<>();
        result.addAll(listPromptSkills());
        result.addAll(listActionSkills());
        return result;
    }

    public boolean skillExists(String skillId) {
        return promptSkillExists(skillId) || actionSkillExists(skillId);
    }

    /**
     * Check if a skill is a prompt skill (vs action skill)
     */
    public boolean isPromptSkill(String skillId) {
        return promptSkillExists(skillId);
    }

    // ---- Record definitions ----

    private record SkillDefinition(String id, String name, String systemMessage) {}
    private record ActionSkillDefinition(String id, String name, String description, String category) {}
}
