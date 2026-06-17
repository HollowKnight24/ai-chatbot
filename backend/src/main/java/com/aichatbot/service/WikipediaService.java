package com.aichatbot.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Wikipedia 技能服务 —— 通过 Wikipedia REST API 实现搜索和摘要查询.
 * 完全免费，无需 API Key.
 *
 * 主 API: en.wikipedia.org (更稳定)
 * 备用: zh.wikipedia.org
 */
@Slf4j
@Service
public class WikipediaService {

    private static final String WIKI_API_EN = "https://en.wikipedia.org/w/api.php";
    private static final String WIKI_REST_EN = "https://en.wikipedia.org/api/rest_v1";
    private static final String WIKI_API_ZH = "https://zh.wikipedia.org/w/api.php";
    private static final String WIKI_REST_ZH = "https://zh.wikipedia.org/api/rest_v1";
    private static final String USER_AGENT = "AI-Chatbot-Wikipedia/1.0";

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Search Wikipedia articles using English Wikipedia API.
     */
    public Map<String, Object> search(String query, int limit) {
        log.info("Wikipedia search: query={}, limit={}", query, limit);
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
            String urlStr = WIKI_API_EN + "?action=query&list=search&srsearch=" + encoded
                    + "&srlimit=" + Math.min(limit, 10) + "&format=json&origin=*";

            String json = httpGet(urlStr);
            List<Map<String, String>> articles = parseSearchResultsWithJackson(json);
            result.put("query", query);
            result.put("count", articles.size());
            result.put("articles", articles);
            log.info("Wikipedia search completed: query={}, results={}", query, articles.size());
        } catch (Exception e) {
            log.error("Wikipedia search failed: query={}", query, e);
            result.put("error", "搜索失败: " + e.getMessage());
            result.put("query", query);
            result.put("count", 0);
            result.put("articles", List.of());
        }
        return result;
    }

    /**
     * Get article summary by title using English Wikipedia REST API.
     */
    public Map<String, Object> getSummary(String title) {
        log.info("Wikipedia summary: title={}", title);
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            String encoded = URLEncoder.encode(title.replace(' ', '_'), StandardCharsets.UTF_8);
            String urlStr = WIKI_REST_EN + "/page/summary/" + encoded + "?redirect=true";

            String json = httpGet(urlStr);
            JsonNode root = objectMapper.readTree(json);

            result.put("title", nodeToString(root.get("title")));
            result.put("extract", nodeToString(root.get("extract")));
            result.put("description", nodeToString(root.get("description")));

            JsonNode contentUrls = root.get("content_urls");
            if (contentUrls != null) {
                JsonNode desktop = contentUrls.get("desktop");
                if (desktop != null) {
                    result.put("url", nodeToString(desktop.get("page")));
                }
            }
            log.info("Wikipedia summary completed: title={}", result.get("title"));
        } catch (Exception e) {
            log.error("Wikipedia summary failed: title={}", title, e);
            result.put("error", "获取摘要失败: " + e.getMessage());
            result.put("title", title);
        }
        return result;
    }

    /**
     * Format article as readable text.
     */
    public String formatArticle(Map<String, Object> article) {
        if (article.containsKey("error")) {
            return "❌ " + article.get("error") + "\n\n提示：请检查文章标题拼写，或尝试使用英文标题。\n例如: Java, Spring Framework, Artificial Intelligence";
        }

        StringBuilder sb = new StringBuilder();
        String title = Objects.toString(article.get("title"), "Unknown");
        String extract = Objects.toString(article.get("extract"), "");
        String description = Objects.toString(article.get("description"), "");
        String url = Objects.toString(article.get("url"), "");

        sb.append("📚 **").append(title).append("**\n");
        if (!description.isEmpty() && !"null".equals(description)) {
            sb.append("📝 ").append(description).append("\n\n");
        }
        if (!extract.isEmpty() && !"null".equals(extract)) {
            sb.append(extract).append("\n\n");
        }
        if (!url.isEmpty() && !"null".equals(url)) {
            sb.append("🔗 ").append(url);
        }
        return sb.toString();
    }

    /**
     * Format search results as readable text.
     */
    public String formatSearchResults(Map<String, Object> searchResult) {
        if (searchResult.containsKey("error")) {
            return "❌ Wikipedia搜索失败: " + searchResult.get("error") +
                   "\n\n提示：请检查网络连接，或尝试更具体的关键词。";
        }

        StringBuilder sb = new StringBuilder();
        String query = Objects.toString(searchResult.get("query"), "");

        @SuppressWarnings("unchecked")
        List<Map<String, String>> articles = (List<Map<String, String>>) searchResult.get("articles");
        sb.append("📚 **Wikipedia 搜索结果: ").append(query).append("**\n\n");

        if (articles == null || articles.isEmpty()) {
            sb.append("未找到相关文章，请尝试其他关键词。");
        } else {
            for (int i = 0; i < articles.size(); i++) {
                Map<String, String> article = articles.get(i);
                String title = article.getOrDefault("title", "");
                String snippet = article.getOrDefault("snippet", "").replaceAll("<[^>]+>", "");
                sb.append(i + 1).append(". **").append(title).append("**\n");
                sb.append("   ").append(snippet).append("\n");
                sb.append("   🔗 https://en.wikipedia.org/wiki/")
                        .append(title.replace(' ', '_')).append("\n\n");
            }
        }
        return sb.toString();
    }

    // ---- HTTP client ----

    private String httpGet(String urlStr) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", USER_AGENT);
        conn.setRequestProperty("Accept", "application/json");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        conn.setInstanceFollowRedirects(true);

        int status = conn.getResponseCode();
        if (status >= 300) {
            // Try to read error body
            try (BufferedReader errReader = new BufferedReader(
                    new InputStreamReader(conn.getErrorStream() != null ? conn.getErrorStream() : conn.getInputStream(),
                            StandardCharsets.UTF_8))) {
                StringBuilder errBody = new StringBuilder();
                String line;
                while ((line = errReader.readLine()) != null) {
                    errBody.append(line);
                }
                throw new Exception("HTTP " + status + ": " + errBody.substring(0, Math.min(200, errBody.length())));
            }
        }

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            return response.toString();
        }
    }

    // ---- JSON parsing with Jackson ----

    private List<Map<String, String>> parseSearchResultsWithJackson(String json) {
        List<Map<String, String>> articles = new ArrayList<>();
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode searchArray = root.at("/query/search");
            if (searchArray != null && searchArray.isArray()) {
                for (JsonNode item : searchArray) {
                    Map<String, String> article = new LinkedHashMap<>();
                    article.put("title", nodeToString(item.get("title")));
                    article.put("snippet", nodeToString(item.get("snippet")));
                    article.put("url", "https://en.wikipedia.org/wiki/" +
                            nodeToString(item.get("title")).replace(' ', '_'));
                    articles.add(article);
                }
            }
        } catch (Exception e) {
            log.warn("Failed to parse search results with Jackson: {}", e.getMessage());
        }
        return articles;
    }

    private String nodeToString(JsonNode node) {
        return node == null || node.isNull() ? "" : node.asText();
    }
}
