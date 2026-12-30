package com.example.ailearning.controller;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.deepseek.DeepSeekChatModel;
import org.springframework.ai.deepseek.DeepSeekChatOptions;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

/**
 * @author yangjian
 * @version v1.0
 * @description
 * @createTime 2026/12/30 13:15
 * @lastUpdateTime 2026/12/30 13:15
 */
@RestController
public class ChatDeepseekController {

    private final DeepSeekChatModel chatModel;

    public ChatDeepseekController(DeepSeekChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @GetMapping("/chat")
    public String chat(
        @RequestParam String message,
        @RequestParam(defaultValue = "0.7") Double temperature,
        @RequestParam(required = false) String system
    ) {
        List<Message> messages = new ArrayList<>();
        if (system != null && !system.isBlank()) {
            messages.add(new SystemMessage(system));
        }
        messages.add(new UserMessage(message));

        return call(messages, temperature, "GET");
    }

    @PostMapping("/chat")
    public String chatPost(@RequestBody ChatRequest request) {
        List<Message> messages = new ArrayList<>();
        if (request.system() != null && !request.system().isBlank()) {
            messages.add(new SystemMessage(request.system()));
        }
        if (request.messages() != null) {
            for (Msg m : request.messages()) {
                switch (m.role()) {
                    case "system" -> messages.add(new SystemMessage(m.content()));
                    case "assistant" -> messages.add(new AssistantMessage(m.content()));
                    default -> messages.add(new UserMessage(m.content()));
                }
            }
        }
        return call(messages, request.temperature() == null ? 0.7 : request.temperature(), "POST");
    }

    private String call(List<Message> messages, Double temperature, String tag) {
        long start = System.currentTimeMillis();
        ChatResponse response = chatModel.call(new Prompt(
            messages,
            DeepSeekChatOptions.builder()
                .temperature(temperature)
                .disableThinking() // 关键：显式关闭思考模式
                .maxTokens(512) // 防高温/长文档输出失控，可按实验调整
                .build()
        ));
        long cost = System.currentTimeMillis() - start;

        System.out.println(tag + " temperature=" + temperature
            + ", costMs=" + cost
            + ", usage=" + response.getMetadata().getUsage());

        return response.getResult().getOutput().getText();
    }

    public record ChatRequest(String system, List<Msg> messages, Double temperature) {}
    public record Msg(String role, String content) {}
}