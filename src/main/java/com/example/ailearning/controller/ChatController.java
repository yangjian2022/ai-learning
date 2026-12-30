package com.example.ailearning.controller;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * @author yangjian
 * @version v1.0
 * @description
 * @createTime 2026/12/29 16:39
 * @lastUpdateTime 2026/12/29 16:39
 */
@RestController
public class ChatController {
    private final ChatClient chatClient;

    // Spring 会自动把配置好的 DeepSeek ChatModel 注入进来
    public ChatController(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    @GetMapping("/chatTest")
    public String chat(@RequestParam(defaultValue = "你好，介绍一下你自己") String message) {
        return chatClient.prompt()
            .user(message)
            .call()
            .content();
    }

}








