# ai-learning

> Java 工程师转型 AI 应用的自学记录

🇨🇳 国内访问镜像：[Gitee - ai-learning](https://gitee.com/sky_yangjian/ai-learning)  
🌍 主仓库：[GitHub - ai-learning](https://github.com/yangjian2022/ai-learning)

## 三阶段转型路线

| 阶段 | 主题 | 核心节点 |
|:----:|:----:|:---------|
| 第 1 阶段 | 祛魅 + Prompt | 最小程序跑通、temperature 对比实验、Token 经济学体感 |
| 第 2 阶段 | RAG | 文档切分、Embedding 选型、混合检索、Rerank、增量索引 |
| 第 3 阶段 | Agent | ReAct 范式、结构化工具调用、Plan-and-Execute、多 Agent 编排、状态管理 |

## 第 1 周任务清单

- [x] 最小程序跑通：Spring AI + DeepSeek 接入，/chat 接口可用
- [x] temperature 对比：0.0 / 1.5 / 2.0 三组各 5 次，记录 completionTokens / costMs / 异常样本
- [x] Token 经济学：短问 vs 3000 字长文 promptTokens 对比（38 vs 1509，放大 40 倍）
- [x] System Prompt 有/无对照：增量成本 +53 tokens，输出结构更可控
- [x] 多轮对话上下文记忆：3 轮对话 promptTokens 累加验证
- [x] 提交 GitHub/Gitee，Key 用 `${DEEPSEEK_API_KEY}`，不要提交明文

## 项目结构

```
ai-learning/
├── pom.xml                          # Spring Boot + Spring AI + DeepSeek
├── week1/
│   ├── week1-experiments.md          # 第 1 周实验记录（含截图引用）
│   ├── long-article.txt              # 长文档实验素材（2612 字符）
│   ├── leak-code.txt                 # System Prompt 实验用的烂 Java 代码
│   ├── long-req.json                 # 长文档请求体
│   └── screenshots/                  # 实验截图（temperature / sysprompt / longdoc / multiturn）
└── src/                              # Spring Boot 源码
```

## 快速开始

```bash
# 环境变量
export DEEPSEEK_API_KEY=sk-xxx

# 启动
./mvnw spring-boot:run

# 测试
curl -X POST http://localhost:8080/chat \
  -H "Content-Type: application/json" \
  -d '{"messages":[{"role":"user","content":"用三句话解释什么是Agent"}],"temperature":0.0}'
```

## 生产防护清单（来自第 1 周实验结论）

- max_tokens 上限（防高温失控输出）
- HTTP 连接/读取超时（防 42s 拖死线程）
- 结构化校验 + 重试（替代固定字符串断言）
- 可观测性：监控单次 Token 消耗与 P95 延迟
- 高风险写操作：幂等 + 人工确认

> AI生成
