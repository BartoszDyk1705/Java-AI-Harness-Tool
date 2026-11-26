package com.project.ai;

import java.io.Serializable;
import java.time.LocalDateTime;

public class ChatMessage implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String role;
    private final String content;
    private final LocalDateTime timestamp;

    // Optional metadata for tool call / tool response messages
    private final String toolCallId;
    private final String toolName;

    public ChatMessage(String role, String content) {
        this(role, content, null, null);
    }

    public ChatMessage(String role, String content, String toolCallId, String toolName) {
        if (role == null || role.isBlank()) {
            throw new IllegalArgumentException("Message role cannot be null or blank");
        }
        this.role = role;
        this.content = content != null ? content : "";
        this.timestamp = LocalDateTime.now();
        this.toolCallId = toolCallId;
        this.toolName = toolName;
    }

    public String getRole() {
        return role;
    }

    public String getContent() {
        return content;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public String getToolCallId() {
        return toolCallId;
    }

    public String getToolName() {
        return toolName;
    }

    @Override
    public String toString() {
        return "[" + role.toUpperCase() + "] " + content;
    }
}