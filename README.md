# AI ChatBot - 智能对话机器人

基于 Spring Boot + LangChain4j + DeepSeek + Vue 3 的 AI 对话机器人学习项目，涵盖提示词工程、上下文工程、RAG知识库、工具调用、MCP调用和Skills等 AI 应用关键技术。

## 技术栈

| 层级 | 技术 |
|------|------|
| **后端框架** | Spring Boot 3.3.5 |
| **AI框架** | LangChain4j 1.0.0 / 1.0.0-beta5 |
| **AI模型** | DeepSeek (deepseek-chat) |
| **嵌入模型** | AllMiniLmL6V2 (免费本地) |
| **向量存储** | InMemoryEmbeddingStore (本地内存) |
| **前端框架** | Vue 3 + Vite |
| **构建工具** | Maven (后端) / npm (前端) |

## 项目结构

```
ai-chatbot/
├── backend/                              # Spring Boot 后端
│   ├── pom.xml
│   └── src/main/java/com/aichatbot/
│       ├── AiChatbotApplication.java     # 启动入口
│       ├── config/                       # 配置类
│       │   ├── AIConfig.java             # AI模型配置
│       │   ├── McpConfig.java            # MCP客户端配置 (McpToolProvider)
│       │   ├── RagConfig.java            # RAG配置 (ContentRetriever)
│       │   └── WebConfig.java            # CORS配置
│       ├── controller/                   # REST API
│       │   ├── ChatController.java       # 对话接口 (AiServices流式/同步)
│       │   ├── RagController.java        # 知识库接口
│       │   ├── ToolController.java       # 工具接口 (直接执行)
│       │   ├── SkillController.java      # 技能接口
│       │   └── McpSseController.java     # MCP SSE 端点 (JSON-RPC 2.0)
│       ├── service/                      # 业务逻辑
│       │   ├── ChatService.java          # 对话服务 (AutoAssistant + StreamingAutoAssistant)
│       │   ├── RagService.java           # RAG服务
│       │   ├── SkillService.java         # 技能服务
│       │   └── WikipediaService.java     # Wikipedia 搜索/摘要
│       ├── tool/                         # 工具实现
│       │   ├── ToolRegistry.java         # 内置工具注册中心
│       │   ├── WeatherTool.java          # 天气查询 (wttr.in)
│       │   ├── CalculatorTool.java       # 计算器
│       │   └── DateTimeTool.java         # 日期时间
│       ├── mcp/                          # MCP协议支持
│       │   ├── McpSseSession.java        # SSE会话管理
│       │   └── McpService.java           # MCP服务
│       └── skill/                        # 技能定义
└── frontend/                             # Vue 3 前端
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── App.vue
        ├── main.js
        ├── assets/styles.css
        └── components/
            ├── ChatWindow.vue            # 对话窗口 (无手动按钮,AI自动判断)
            ├── Sidebar.vue               # 侧边栏
            ├── RagPanel.vue              # 知识库面板
            ├── ToolsPanel.vue            # 工具面板 (含MCP SSE)
            └── SkillsPanel.vue           # 技能面板
```

## 快速开始

### 前提条件

- JDK 17+
- Node.js 18+
- DeepSeek API Key (注册地址: https://platform.deepseek.com)

### 环境配置

复制 `.env.local` 并填入你的 DeepSeek API Key：

```bash
# .env.local
DEEPSEEK_API_KEY=sk-your-api-key-here
```

> API Key 获取地址: https://platform.deepseek.com/api_keys
>
> `.env.local` 已在 `.gitignore` 中排除，不会被提交到版本控制。

### 后端启动

**方式一：IDEA 启动（推荐）**

1. 使用 IDEA 打开 `backend/` 目录，IDEA 会自动识别 Maven 项目
2. 在 IDEA 运行配置中添加环境变量 `DEEPSEEK_API_KEY=你的APIKey`
3. 运行 `AiChatbotApplication.java` 主类

**方式二：命令行启动**

```bash
cd backend
set DEEPSEEK_API_KEY=sk-你的key
mvn spring-boot:run
```

**方式三：打包运行**

```bash
cd backend
mvn package -DskipTests
set DEEPSEEK_API_KEY=sk-你的key
java -jar target/ai-chatbot-backend-1.0.0.jar
```

后端服务启动在 http://localhost:8080

### 前端启动

**方式一：IDEA 启动（推荐）**

1. 确保已安装 Node.js 18+，并在 IDEA 中配置 Node.js 解释器
2. 使用 IDEA 打开项目根目录 `ai-chatbot/`，IDEA 会自动识别前端模块
3. 打开 `frontend/` 目录，在终端中执行 `npm install`（仅首次）
4. 在 IDEA 右上角运行配置下拉菜单中选择 `frontend-dev`，点击运行
5. 或者直接打开 `frontend/package.json`，点击 `dev` 脚本左侧的绿色三角图标运行

**方式二：命令行启动**

```bash
cd frontend
npm install
npm run dev
```

前端开发服务器启动在 http://localhost:5173，API 请求自动代理到 `localhost:8080`

### API 接口

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /api/chat/send | 发送消息 (AiServices统一对话) |
| POST | /api/chat/stream | 流式对话 (SSE) |
| GET | /api/chat/history | 获取对话历史 |
| DELETE | /api/chat/history | 清除对话历史 |
| POST | /api/rag/query | RAG知识库查询 |
| GET | /api/rag/documents | 文档列表 |
| POST | /api/rag/reload | 重新加载文档 |
| GET | /api/tools/list | 工具列表 |
| POST | /api/tools/execute | 执行工具 |
| GET | /api/skills/list | 技能列表 |
| POST | /api/skills/activate | 激活技能 |
| POST | /api/skills/deactivate | 停用技能 |
| GET | /api/mcp/sse | MCP SSE连接 |
| POST | /api/mcp/message | MCP JSON-RPC消息 |

## 功能特性

### 1. AiServices 统一对话引擎

对话完全由 LangChain4j AiServices 驱动，AI 根据用户输入自动判断：
- **工具调用** — 天气、计算器、时间、网页抓取
- **RAG检索** — 从知识库检索相关文档
- **直接回答** — 使用模型知识直接回复

用户无需手动勾选任何选项，对话输入框纯粹简洁。

### 2. 提示词工程 (Prompt Engineering)

通过 Skills 面板切换不同的 System Prompt 模板，改变 AI 的行为模式。
包含代码助手、翻译专家、写作助手、头脑风暴等预设模板。

### 3. 上下文工程 (Context Engineering)

- 多轮对话记忆 (MessageWindowChatMemory)
- 20轮对话窗口，自动管理上下文长度
- 每个会话独立的内存空间

### 4. RAG 知识库

- 本地文档向量化和索引
- 免费本地嵌入模型 (AllMiniLmL6V2)
- 内存向量数据库 (InMemoryEmbeddingStore)
- ContentRetriever 通过 AiServices 自动集成，AI 判断何时检索
- 支持 txt、pdf、docx、md 格式

### 5. 工具调用 (Tool Calling)

工具通过两种方式注入 AiServices：

**内置工具 (.tools 静态注入)**

```
ToolRegistry.getBuiltinTools()
  ├── WeatherTool.getWeather(city)         # wttr.in 免费天气API
  ├── CalculatorTool.calculate(expression) # 数学计算 (ScriptEngine + 回退解析器)
  └── DateTimeTool.getCurrentDateTime(tz)  # 日期时间查询
```

**MCP工具 (.toolProvider 动态注入)**

```
McpToolProvider (langchain4j-mcp)
  └── web_fetch(url)  # 网页抓取，通过 SSE 自托管 MCP 服务
```

`ToolRegistry` 管理内置工具列表，MCP 工具通过 `McpToolProvider` 与 `DefaultMcpClient` 从自托管 MCP SSE 端点动态获取。两者互补：
- 内置工具直接注入，响应快速，无需额外网络开销
- MCP 工具通过标准协议连接，支持远程/本地工具扩展

### 6. MCP 调用 (Model Context Protocol)

MCP 通过 LangChain4j 内置 MCP 支持实现，完全自托管：

- **McpConfig** — 配置 `DefaultMcpClient`，通过 `HttpMcpTransport` (SSE) 连接自托管 MCP SSE 端点
- **McpToolProvider** — 将 MCP 工具动态注入 AiServices，AI 自动判断调用
- **McpSseController** — 实现 MCP JSON-RPC 2.0 over SSE 服务端
- **McpSseSession** — SSE 会话管理
- **McpService** — MCP 业务逻辑

架构链路：`AiServices → McpToolProvider → DefaultMcpClient → HttpMcpTransport(SSE) → McpSseController(自托管)`

完全自托管，无需 Node.js、无需外部 MCP Server、无需 API Key。

### 7. Skills 技能

- **提示词技能** — 通用助手、代码助手、翻译专家、写作助手、头脑风暴、知识问答
- **动作技能** — Wikipedia 搜索/摘要 (免费 REST API)
- 提示词技能切换 System Prompt，动作技能执行实际API调用

## 架构要点

```
用户输入 → ChatController
              ↓
         ChatService.chat(sessionId, message)
              ↓
         AiServices.builder()
           .chatModel(deepSeekChatModel)
           .chatMemory(MessageWindowChatMemory)    ← 上下文记忆
           .tools(toolRegistry.getBuiltinTools())   ← 内置工具 (天气/计算/时间)
           .toolProvider(mcpToolProvider)           ← MCP工具供应 (网页抓取)
           .contentRetriever(contentRetriever)      ← RAG知识库检索
           .systemMessageProvider(skillPrompt)      ← 提示词工程
           .build()
              ↓
         AutoAssistant.chat(message)
              ↓
         AI 自动: 分析意图 → 调用工具/检索知识库/直接回答
              ↓
         返回结果 → 记录历史 → 返回前端
```
