package com.aichatbot.service;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * RAG (检索增强生成) 服务 —— 核心流程:
 * 1. 启动时将 documents/ 目录下的 txt 文件分片并向量化存入内存向量库
 * 2. 查询时将问题向量化 → 在向量库中搜索最相似的文本片段 → 拼接成 prompt → 交给 AI 回答
 *
 * 向量模型: AllMiniLmL6V2 (本地运行, 免费, 384维)
 * 分片策略: 递归分片, 每段500字符, 重叠50字符
 */
@Service
@Slf4j
public class RagService {

    @Autowired
    private EmbeddingModel embeddingModel;

    @Autowired
    private EmbeddingStore<TextSegment> embeddingStore;

    @Autowired
    private ChatModel chatModel;

    @Value("${rag.document-path:classpath:documents/}")
    private String documentPath;

    @Value("${rag.max-results:3}")
    private int maxResults;

    @Value("${rag.min-score:0.6}")
    private double minScore;

    private final Map<String, String> documentContents = new LinkedHashMap<>();

    @PostConstruct
    public void init() {
        loadDocuments();
    }

    public void loadDocuments() {
        try {
            documentContents.clear();

            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources(documentPath + "**/*.txt");

            for (Resource resource : resources) {
                String filename = resource.getFilename();
                String content = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

                documentContents.put(filename, content);

                Document document = Document.from(content);
                List<TextSegment> segments = DocumentSplitters.recursive(500, 50).split(document);

                Response<List<Embedding>> embeddingsResponse = embeddingModel.embedAll(segments);
                embeddingStore.addAll(embeddingsResponse.content(), segments);

                log.info("Loaded document: {} with {} segments", filename, segments.size());
            }

            log.info("RAG initialized with {} documents", documentContents.size());
        } catch (IOException e) {
            log.error("Failed to load documents", e);
        }
    }

    public String query(String question) {
        log.info("RAG query: question={}", question != null ? question.substring(0, Math.min(80, question.length())) : null);
        long startTime = System.currentTimeMillis();

        Response<Embedding> questionEmbeddingResponse = embeddingModel.embed(question);
        Embedding questionEmbedding = questionEmbeddingResponse.content();

        EmbeddingSearchResult<TextSegment> result = embeddingStore.search(
                EmbeddingSearchRequest.builder()
                        .queryEmbedding(questionEmbedding)
                        .maxResults(maxResults)
                        .minScore(minScore)
                        .build()
        );

        List<TextSegment> relevantSegments = result.matches().stream()
                .map(match -> match.embedded())
                .collect(Collectors.toList());

        if (relevantSegments.isEmpty()) {
            log.info("RAG query: no relevant documents found for question");
            return "未找到与您问题相关的文档内容。";
        }

        log.debug("RAG query: found {} relevant segments", relevantSegments.size());

        StringBuilder context = new StringBuilder();
        context.append("以下是知识库中与您问题相关的内容：\n\n");
        for (int i = 0; i < relevantSegments.size(); i++) {
            context.append("【参考片段").append(i + 1).append("】\n");
            context.append(relevantSegments.get(i).text()).append("\n\n");
        }

        String prompt = String.format(
                "%s\n\n基于以上参考内容，请回答用户的提问：%s\n\n如果参考内容无法回答问题，请如实告知。请用中文回复。",
                context.toString(), question
        );

        String answer = chatModel.chat(prompt);
        long elapsed = System.currentTimeMillis() - startTime;
        log.info("RAG query completed: answerLength={}, relevantSegments={}, elapsed={}ms",
                answer != null ? answer.length() : 0, relevantSegments.size(), elapsed);
        return answer;
    }

    public Map<String, Object> getDocumentList() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", documentContents.size());
        result.put("documents", documentContents.keySet().stream()
                .map(name -> {
                    Map<String, Object> doc = new LinkedHashMap<>();
                    doc.put("name", name);
                    doc.put("size", documentContents.get(name).length());
                    return doc;
                })
                .collect(Collectors.toList()));
        return result;
    }
}
