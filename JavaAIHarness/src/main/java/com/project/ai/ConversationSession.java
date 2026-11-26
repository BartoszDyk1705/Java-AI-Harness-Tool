package com.project.ai;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class ConversationSession implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String sessionId;
    private final LocalDateTime createdAt;
    private final List<ChatMessage> messages;
    private String lastSummary;

    public ConversationSession() {
        this.sessionId = UUID.randomUUID().toString();
        this.createdAt = LocalDateTime.now();
        this.messages = new ArrayList<>();
        this.lastSummary = "";
    }

    // Exact signature from UML
    public void addMessage(String role, String content) {
        ChatMessage msg = new ChatMessage(role, content);
        messages.add(msg);

        // Automatically track the latest assistant text response as lastSummary
        // so SaveReportTool or UI export can grab it directly
        if ("assistant".equalsIgnoreCase(role) && content != null && !content.isBlank()) {
            this.lastSummary = content;
        }
    }

    // Helper overload for tool responses (role = "tool") in AiClientService
    public void addToolMessage(String toolCallId, String toolName, String content) {
        messages.add(new ChatMessage("tool", content, toolCallId, toolName));
    }

    // Exact signature from UML (returns unmodifiable view to protect encapsulation)
    public List<ChatMessage> getMessages() {
        return Collections.unmodifiableList(messages);
    }

    // Exact signature from UML
    public void clearHistory() {
        messages.clear();
        lastSummary = "";
    }

    // Exact signature from UML
    public String getLastSummary() {
        return lastSummary;
    }

    // Useful getters for UI status bar, report headers, or SessionSerializer logs
    public String getSessionId() {
        return sessionId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setLastSummary(String lastSummary) {
        this.lastSummary = lastSummary != null ? lastSummary : "";
    }
}