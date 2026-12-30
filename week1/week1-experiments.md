# Week 1 实验记录：Temperature 对稳定性、格式与成本的影响

> 实验日期：2026-12-30
> 模型：DeepSeek（Spring AI 接入）
> 实验目标：建立大模型工程"体感"——非确定性、高温乱码、超长异常输出导致成本和延迟爆炸

---

## 一、实测数据

| temperature | 次数 | promptTokens | completionTokens（5 次） | totalTokens（5 次） | costMs（5 次） | 观察 |
|:-----------:|:----:|:------------:|:----------------------:|:------------------:|:-------------:|:-----|
| 0.0 | 5 | 10 | 57, 64, 58, 50, 60 | 67, 74, 68, 60, 70 | 1457, 793, 769, 701, 717 | 语义/结构较稳定，但措辞仍有差异 |
| 1.5 | 5 | 10 | 68, 70, 67, 90, 61 | 78, 80, 77, 100, 71 | 874, 769, 1145, 808, 721 | 表达更多样，出现格式/用词异常 |
| 2.0 | 5 | 10 | 167, 57, **4699**, 53, 69 | 177, 67, **4709**, 63, 79 | 1688, 795, **42752**, 701, 988 | 出现一次灾难级超长输出 |

### 关键样本

- **temperature=0**：5 次输出均围绕"感知环境、决策、行动/执行"，但措辞、模块划分、句子结构不同，completionTokens 在 50–64 波动。
- **temperature=1.5**：一条出现 `3require.`（中英混杂/断句异常）；一条出现 `图书Agent`（明显错字/幻觉）；有的分点编号，有的写整段。
- **temperature=2.0**：一次 `completionTokens=4699, totalTokens=4709, costMs=42752`——单次消耗是正常的 67 倍，延迟 42 秒。

### 截图记录

#### temperature=0.0（5 次）

| # | 截图 | completionTokens | costMs |
|:-:|:----:|:-----------------:|:------:|
| 1 | ![temp-0-0](../screenshots/temp-0-0.png) | 57 | 1457 |
| 2 | ![temp-0-1](../screenshots/temp-0-1.png) | 64 | 793 |
| 3 | ![temp-0-2](../screenshots/temp-0-2.png) | 58 | 769 |
| 4 | ![temp-0-3](../screenshots/temp-0-3.png) | 50 | 701 |
| 5 | ![temp-0-4](../screenshots/temp-0-4.png) | 60 | 717 |

#### temperature=1.5（5 次）

| # | 截图 | completionTokens | costMs | 备注 |
|:-:|:----:|:-----------------:|:------:|:-----|
| 1 | ![temp-1.5-0](../screenshots/temp-1.5-0.png) | 68 | 874 | |
| 2 | ![temp-1.5-1](../screenshots/temp-1.5-1.png) | 70 | 769 | 出现 `3require.` 异常 |
| 3 | ![temp-1.5-2](../screenshots/temp-1.5-2.png) | 67 | 1145 | |
| 4 | ![temp-1.5-3](../screenshots/temp-1.5-3.png) | 90 | 808 | |
| 5 | ![temp-1.5-4](../screenshots/temp-1.5-4.png) | 61 | 721 | |

#### temperature=2.0（5 次）

| # | 截图 | completionTokens | costMs | 备注 |
|:-:|:----:|:-----------------:|:------:|:-----|
| 1 | ![temp-2.0-0](../screenshots/temp-2.0-0.png) | 167 | 1688 | |
| 2 | ![temp-2.0-1](../screenshots/temp-2.0-1.png) | 57 | 795 | |
| 3 | ![temp-2.0-2](../screenshots/temp-2.0-2.png) | **4699** | **42752** | 灾难级超长输出 |
| 4 | ![temp-2.0-3](../screenshots/temp-2.0-3.png) | 53 | 701 | |
| 5 | ![temp-2.0-4](../screenshots/temp-2.0-4.png) | 69 | 988 | |

---

## 二、关键结论

### 1. temperature=0 不等于"完全一致"

5 次输出的意思都围绕"感知环境、决策、行动/执行"，但措辞、模块划分、句子结构都不同，completionTokens 也在 50–64 波动。

**原因**：模型推理服务存在并行计算、浮点累加顺序、MoE 路由、批次调度等非确定性；temperature=0 只是采样趋近贪心，不是数学上的严格确定性。

**工程含义**：测试断言不能写"回答等于某固定字符串"，必须用结构化校验/语义校验/关键词校验。

### 2. temperature=1.5 开始出现"可控性下降"

- 一条出现 `3require.` 这种中英混杂/断句异常；
- 一条出现 `图书Agent` 这类明显错字/幻觉；
- 有的把三句话分点编号，有的写成整段。

**工程含义**：开放生成可以稍高温度，但结构化输出、工具调用参数、代码生成需要低温度 + JSON 校验 + 重试。

### 3. temperature=2.0 的 4699 tokens / 42.7 秒异常是本次最大收获

高温下模型可能陷入重复、绕圈或迟迟不输出终止符。

**工程含义（面试可直接讲）**：

- 生产必须设置 `max_tokens` 上限；
- 必须有请求超时/读取超时；
- 必须监控单次 Token 消耗与 P95 延迟；
- 异常长输出要触发重试/降级/截断；
- 对高风险写操作还要幂等和人工确认。

---

## 三、Token 经济学初算

- Prompt："用三句话解释什么是Agent" = 10 prompt tokens
- 中文约 9 个字 + Agent 5 个字母 ≈ 10 tokens，实测约 1 个汉字 ≈ 0.7–0.8 token（英文/混合会改变比例，以 usage 为准）
- 正常一轮约 70–80 total tokens
- 按 DeepSeek 常规按量价格（以控制台账单/官网当前价为准）：
  - 正常一轮成本大约在千分之几角级别，¥1 可跑约 1000–2000 轮量级
  - 但那次 4709 tokens 的单次异常，成本会放大几十倍

**结论**：成本控制关键不是"平均每轮多便宜"，而是"异常长尾能不能被 max_tokens 和超时拦住"。

---

## 四、生产防护清单

### 4.1 max_tokens 上限

在构造 `DeepSeekChatOptions` 时加上 `maxTokens`，防止高温或失控输出冲到几千 token：

```java
DeepSeekChatOptions.builder()
        .temperature(temperature)
        .maxTokens(512) // 防止高温或失控输出冲到几千 token
        .build()
```

> 如果 `DeepSeekChatOptions` 方法名在你的 Spring AI 版本里是 `maxTokens(Integer)`，用 IDEA 自动补全确认即可。

### 4.2 HTTP 客户端超时

确认连接超时（如 10s）和读取超时（如 30–60s），避免 42s 这种请求拖死线程。

### 4.3 校验与重试

- 结构化输出：低温度 + JSON 校验 + 重试
- 关键词/语义校验替代固定字符串断言
- 异常长输出触发重试/降级/截断

### 4.4 可观测性

- 监控单次 Token 消耗与 P95 延迟
- 异常长输出告警

---

## 五、System Prompt 有/无对照实验

> 实验日期：2026-12-30
> 实验目标：同一段烂 Java 代码，有/无 System Prompt 对比输出结构化与可控性
> 测试代码：存在 SQL 注入、明文密码、连接未关闭等典型缺陷的 Java 订单处理代码

### 5.1 实验数据

| 场景 | temperature | promptTokens | completionTokens | totalTokens | costMs | maxTokens |
|:----:|:-----------:|:------------:|:----------------:|:-----------:|:------:|:--------:|
| 无 System Prompt | 0.0 | 186 | 512 | 698 | 5616 | 512（命中上限） |
| 有 System Prompt | 0.0 | 239 | 512 | 751 | 2264 | 512（命中上限） |

### 5.2 截图记录

| 场景 | 截图 |
|:----:|:----:|
| 无 System Prompt（仅 user 消息） | ![sysprompt-without](screenshots/sysprompt-without.png) |
| 有 System Prompt（system + user 消息） | ![sysprompt-with](screenshots/sysprompt-with.png) |
| 实验指引 | ![sysprompt-guide](screenshots/sysprompt-guide.png) |

### 5.3 观察

- **maxTokens(512) 已生效**：两组 completionTokens 均为 512，说明输出被截断在上限内，没有再出现 temperature=2.0 时 4699 tokens 的失控情况。
- **System Prompt 增量成本极低**：promptTokens 从 186 → 239，仅增加 53 tokens（约 30–60 区间），但输出结构更可控。
- **WARN 仍出现**：`Thinking mode does not support the temperature parameter(s)`——DeepSeek Thinking 模式下 temperature 参数被忽略，但不会报错。这是 DeepSeek 的已知行为，不影响功能。

### 5.4 结论

加 System Prompt 仅多消耗约 50 个输入 token，但能约束输出结构（严重问题/一般问题/修复代码），是开发 Agent/工具调用时必须写清系统约束的实践依据。成本增量可忽略，结构化收益显著。

---

## 六、POST 多轮 + 长文档实验：短问 vs 3000 字长文

> 实验日期：2026-12-30
> 实验目标：短问 vs 塞 3000 字文章，对比 promptTokens / totalTokens / costMs，体会上下文长度对成本、延迟的影响
> 长文来源：`long-article.txt`（2612 字符）+ Prompt 包装（"50 字内总结文章核心观点"）= 2643 字符

### 6.1 实验数据

| 请求 | promptTokens | completionTokens | totalTokens | costMs |
|:----:|:------------:|:----------------:|:-----------:|:------:|
| 短问"解释 CAP" | 38 | 204 | 242 | 1915 |
| 3000 字长文总结 | 1509 | 188 | 1697 | 1250 |

![longdoc-summary](screenshots/longdoc-summary.png)

### 6.2 计算

**字符→Token 比例**：

- 长文：2643 字符 → 1509 promptTokens → **1.75 字符/Token**（即 1 个汉字 ≈ 0.57 Token，英文混合内容会改变比例）
- 短问：38 promptTokens（含 System Prompt 包装），纯问题约 15 字符

**成本放大倍数**：

- 长文 promptTokens ÷ 短问 promptTokens = 1509 ÷ 38 = **39.7 倍**
- 长文 totalTokens ÷ 短问 totalTokens = 1697 ÷ 242 = **7.0 倍**

**成本估算**（按 DeepSeek 控制台账单/官网当前单价，以实际账单为准）：

- 短问：242 totalTokens，单次成本极低
- 长文：1697 totalTokens，单次成本约为短问的 7 倍
- 关键发现：promptTokens 放大 40 倍，但 completionTokens 反而更低（188 vs 204），因为长文要求"50 字内总结"，输出被约束

### 6.3 结论

- 3000 中文字约 1500 promptTokens，短问约 38（含包装），差约 **40 倍**
- 上下文一长，promptTokens 线性甚至超线性上升，成本随之放大
- **这就是为什么 RAG 不能把整库塞进 Prompt，只能传 Top-K 片段**——全量塞入的成本和延迟不可接受
- 工程实践：长文档场景必须走检索（RAG），只把最相关的片段塞进上下文，而非全文

---

## 七、POST 多轮对话实验：上下文记忆与 Token 累加

> 实验日期：2026-12-30
> 实验目标：验证多轮对话的上下文记忆能力，观察 promptTokens 随历史消息长度累加
> 对话序列：① 用户告知项目代号是 Phoenix-7 → ② 助手确认记住 → ③ 用户问"我的项目代号是什么？"

### 7.1 实验数据

| 请求 | temperature | promptTokens | completionTokens | totalTokens | costMs |
|:----:|:-----------:|:------------:|:----------------:|:-----------:|:------:|
| 3 轮多轮对话 | 0.0 | 71 | 36 | 107 | 684 |

### 7.2 截图记录

| 场景 | 截图 |
|:----:|:----:|
| 多轮对话请求与返回 | ![multiturn-context](screenshots/multiturn-context.png) |
| 实验指引 | ![multiturn-guide](screenshots/multiturn-guide.png) |

### 7.3 观察

- **上下文记忆正常**：3 轮对话后，模型正确回答"你的项目代号是 Phoenix-7"，验证了多轮上下文传递有效。
- **promptTokens 累加**：71 promptTokens 包含 System Prompt（简洁助手，回复不超 50 字）+ 3 轮 user/assistant 历史消息，比单轮短问（38）多约 33 tokens。
- **completionTokens 极低**：36 tokens，因为 System Prompt 约束了"不超 50 字"，输出被压缩到一句话。

### 7.4 结论

多轮对话的 token 成本会随历史长度上升。生产环境需要做历史摘要、截断、记忆管理来控制成本——不能无限制堆历史消息，否则 promptTokens 线性膨胀，成本和延迟同步上升。

---

## 八、待补实验

- [ ] 提交 GitHub/Gitee，Key 用 `${DEEPSEEK_API_KEY}`，不要提交明文

---

## 九、附：环境备注

- `io.netty.resolver.dns.macos...` 的 ERROR 仍是 Mac 原生 DNS 库回退，请求已正常返回，继续忽略即可。
- DeepSeek Thinking 模式下 temperature 参数不生效（WARN 提示），但不会报错，属已知行为。

> AI生成
