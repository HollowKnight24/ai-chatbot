package com.aichatbot.controller;

import com.aichatbot.service.ChatService;
import com.aichatbot.service.SkillService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Skills 接口 —— 支持两种技能:
 * 1) 提示词技能: 激活 System Prompt，切换 AI 行为模式
 * 2) 动作技能: 执行具体操作，如 Wikipedia 搜索/摘要
 */
@Slf4j
@RestController
@RequestMapping("/api/skills")
public class SkillController {

    @Autowired
    private SkillService skillService;

    @Autowired
    private ChatService chatService;

    @GetMapping("/list")
    public List<Map<String, String>> listSkills() {
        log.info("Listing all skills");
        List<Map<String, String>> skills = skillService.listSkills();
        log.debug("Returning {} skills", skills.size());
        return skills;
    }

    @GetMapping("/list/prompt")
    public List<Map<String, String>> listPromptSkills() {
        log.info("Listing prompt skills");
        return skillService.listPromptSkills();
    }

    @GetMapping("/list/action")
    public List<Map<String, String>> listActionSkills() {
        log.info("Listing action skills");
        return skillService.listActionSkills();
    }

    @PostMapping("/activate")
    public Map<String, Object> activateSkill(@RequestBody Map<String, String> request) {
        String sessionId = request.get("sessionId");
        String skillId = request.get("skillId");

        log.info("Activate skill: sessionId={}, skillId={}", sessionId, skillId);

        if (!skillService.skillExists(skillId)) {
            log.warn("Skill not found: skillId={}", skillId);
            return Map.of("status", "error", "message", "技能不存在: " + skillId);
        }

        // Action skills don't need activation — they are executed directly
        if (!skillService.isPromptSkill(skillId)) {
            return Map.of(
                    "status", "action_only",
                    "message", "这是一个动作技能，请使用 /api/skills/execute 接口执行",
                    "skillId", skillId
            );
        }

        chatService.setSkill(sessionId, skillId);
        log.info("Prompt skill activated: sessionId={}, skillId={}", sessionId, skillId);
        return Map.of("status", "ok", "message", "技能已激活: " + skillId);
    }

    @PostMapping("/deactivate")
    public Map<String, String> deactivateSkill(@RequestBody Map<String, String> request) {
        String sessionId = request.get("sessionId");
        log.info("Deactivate skill: sessionId={}", sessionId);
        chatService.removeSkill(sessionId);
        return Map.of("status", "ok", "message", "技能已停用");
    }

    /**
     * Execute an action skill with user input.
     * For Wikipedia search: input = search query
     * For Wikipedia summary: input = article title
     */
    @PostMapping("/execute")
    public Map<String, Object> executeSkill(@RequestBody Map<String, String> request) {
        String skillId = request.get("skillId");
        String input = request.get("input");

        log.info("Execute action skill: skillId={}, input={}", skillId,
                input != null ? input.substring(0, Math.min(50, input.length())) : null);

        if (!skillService.actionSkillExists(skillId)) {
            return Map.of(
                    "status", "error",
                    "message", "未知的动作技能: " + skillId
            );
        }

        String result = skillService.executeActionSkill(skillId, input);
        Map<String, Object> response = new java.util.LinkedHashMap<>();
        response.put("status", "ok");
        response.put("skillId", skillId);
        response.put("input", input);
        response.put("result", result);
        return response;
    }
}
