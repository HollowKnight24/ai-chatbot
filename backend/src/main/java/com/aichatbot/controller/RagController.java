package com.aichatbot.controller;

import com.aichatbot.service.RagService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * RAG知识库接口 —— 提供文档检索问答、文档列表查看、文档重新加载.
 */
@Slf4j
@RestController
@RequestMapping("/api/rag")
public class RagController {

    @Autowired
    private RagService ragService;

    @PostMapping("/query")
    public Map<String, Object> query(@RequestBody Map<String, String> request) {
        String question = request.get("question");
        log.info("RAG query: question={}", question != null ? question.substring(0, Math.min(80, question.length())) : null);
        String answer = ragService.query(question);
        log.info("RAG query completed: answerLength={}", answer != null ? answer.length() : 0);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("question", question);
        result.put("answer", answer);
        return result;
    }

    @GetMapping("/documents")
    public Map<String, Object> listDocuments() {
        log.info("Listing RAG documents");
        Map<String, Object> result = ragService.getDocumentList();
        log.debug("RAG document list returned: count={}", result.get("count"));
        return result;
    }

    @PostMapping("/reload")
    public Map<String, String> reloadDocuments() {
        log.info("Reloading RAG documents");
        ragService.loadDocuments();
        log.info("RAG documents reloaded successfully");
        return Map.of("status", "ok", "message", "文档已重新加载");
    }
}
