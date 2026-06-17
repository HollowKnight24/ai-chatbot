package com.aichatbot.config;

import dev.langchain4j.mcp.McpToolProvider;
import dev.langchain4j.mcp.client.DefaultMcpClient;
import dev.langchain4j.mcp.client.McpClient;
import dev.langchain4j.mcp.client.transport.http.HttpMcpTransport;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import java.time.Duration;

/**
 * MCP 客户端配置 —— 使用 LangChain4j 内置的 MCP 实现.
 *
 * 通过 HttpMcpTransport (SSE) 连接到本项目的自托管 MCP SSE 端点，
 * 由 DefaultMcpClient 管理 MCP 协议握手和工具调用，
 * McpToolProvider 将 MCP 工具动态注入 AiServices.
 *
 * @Lazy 延迟初始化，确保 Web 服务器先启动，避免循环依赖.
 */
@Slf4j
@Configuration
public class McpConfig {

    @Value("${server.port:8080}")
    private int serverPort;

    @Bean
    @Lazy
    public McpClient mcpClient() {
        String sseUrl = "http://localhost:" + serverPort + "/api/mcp/sse";
        log.info("Creating MCP client: sseUrl={}", sseUrl);

        HttpMcpTransport transport = new HttpMcpTransport.Builder()
                .sseUrl(sseUrl)
                .timeout(Duration.ofSeconds(30))
                .build();

        return new DefaultMcpClient.Builder()
                .transport(transport)
                .key("self-hosted-mcp")
                .clientName("ai-chatbot")
                .clientVersion("1.0.0")
                .toolExecutionTimeout(Duration.ofSeconds(30))
                .build();
    }

    @Bean
    @Lazy
    public McpToolProvider mcpToolProvider(McpClient mcpClient) {
        log.info("Creating MCP ToolProvider");
        return new McpToolProvider.Builder()
                .mcpClients(mcpClient)
                .failIfOneServerFails(false)
                .build();
    }
}
