package com.project.ai;

import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.models.chat.completions.ChatCompletionMessage;
import com.openai.models.chat.completions.ChatCompletionToolMessageParam;
import com.openai.models.models.Model;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Objects;

public class AiClientService implements AutoCloseable {

    public static final String DEFAULT_LOCAL_BASE_URL = "http://127.0.0.1:1234/v1";
    public static final String DEFAULT_NIM_BASE_URL = "https://integrate.api.nvidia.com/v1";
    public static final String DEFAULT_NIM_MODEL = "meta/llama-3.1-8b-instruct";

    private static final String DEFAULT_LOCAL_API_KEY = "lm-studio";
    private static final String DEFAULT_CUSTOM_API_KEY = "no-key-required";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(120);

    public enum EndpointMode {
        LOCAL_LM_STUDIO,
        NVIDIA_NIM,
        CUSTOM
    }

    private final ConversationSession session = new ConversationSession();

    private volatile String lastSummary = "";
    private volatile boolean placeholderMode;
    private volatile boolean useCloudFallback = false;
    private volatile EndpointMode endpointMode = EndpointMode.LOCAL_LM_STUDIO;

    private String localBaseUrl;
    private String localApiKey;
    private String localModel;

    private String nimBaseUrl;
    private String nimApiKey;
    private String nimModel;

    private String customBaseUrl;
    private String customApiKey;
    private String customModel;

    private String systemPrompt;
    private Duration requestTimeout = DEFAULT_TIMEOUT;

    private OpenAIClient client;

    /**
     * Creates an {@code AiClientService} defaulting to placeholder mode so callers
     * can test the rest of the application without requiring a live LLM endpoint.
     * Call {@link #setPlaceholderMode(boolean)} with {@code false} or use one of the
     * factory methods to enable real API calls.
     */
    public AiClientService() {
        this(true);
    }

    /**
     * Creates an {@code AiClientService} with optional endpoint defaults loaded from
     * environment variables.
     *
     * @param placeholderMode {@code true} to return simulated placeholder responses,
     *                        {@code false} to send live HTTP requests
     */
    public AiClientService(boolean placeholderMode) {
        this.placeholderMode = placeholderMode;

        this.localBaseUrl = normalizeBaseUrl(firstNonBlank(
                System.getenv("LOCAL_LLM_BASE_URL"),
                System.getenv("LM_STUDIO_BASE_URL"),
                DEFAULT_LOCAL_BASE_URL
        ));
        this.localApiKey = firstNonBlank(
                System.getenv("LOCAL_LLM_API_KEY"),
                System.getenv("LM_STUDIO_API_KEY"),
                DEFAULT_LOCAL_API_KEY
        );
        this.localModel = firstNonBlank(
                System.getenv("LOCAL_LLM_MODEL"),
                System.getenv("LM_STUDIO_MODEL")
        );

        this.nimBaseUrl = normalizeBaseUrl(firstNonBlank(
                System.getenv("NVIDIA_BASE_URL"),
                System.getenv("NIM_BASE_URL"),
                DEFAULT_NIM_BASE_URL
        ));
        this.nimApiKey = firstNonBlank(
                System.getenv("NVIDIA_API_KEY"),
                System.getenv("NIM_API_KEY")
        );
        this.nimModel = firstNonBlank(
                System.getenv("NVIDIA_MODEL"),
                System.getenv("NIM_MODEL"),
                DEFAULT_NIM_MODEL
        );

        String envCustomUrl = firstNonBlank(
                System.getenv("LLM_BASE_URL"),
                System.getenv("OPENAI_BASE_URL")
        );
        this.customBaseUrl = envCustomUrl != null ? normalizeBaseUrl(envCustomUrl) : null;
        this.customApiKey = firstNonBlank(
                System.getenv("LLM_API_KEY"),
                System.getenv("OPENAI_API_KEY")
        );
        this.customModel = firstNonBlank(
                System.getenv("LLM_MODEL"),
                System.getenv("OPENAI_MODEL")
        );
    }

    /**
     * Creates a live {@code AiClientService} connected to any OpenAI-compatible API endpoint.
     */
    public AiClientService(String baseUrl, String apiKey, String modelName) {
        this(false);
        configureCustomEndpoint(baseUrl, apiKey, modelName);
    }

    /**
     * Creates a live {@code AiClientService} targeting local LM Studio on port 1234
     * and auto-detecting the currently loaded model.
     */
    public static AiClientService forLocalLmStudio() {
        return forLocalLmStudio(null);
    }

    /**
     * Creates a live {@code AiClientService} targeting local LM Studio on port 1234.
     */
    public static AiClientService forLocalLmStudio(String modelName) {
        AiClientService service = new AiClientService(false);
        service.configureLocalLmStudio(DEFAULT_LOCAL_BASE_URL, DEFAULT_LOCAL_API_KEY, modelName);
        service.setEndpointMode(EndpointMode.LOCAL_LM_STUDIO);
        return service;
    }

    /**
     * Creates a live {@code AiClientService} targeting NVIDIA NIM.
     */
    public static AiClientService forNvidiaNim(String apiKey, String modelName) {
        AiClientService service = new AiClientService(false);
        service.configureNvidiaNim(DEFAULT_NIM_BASE_URL, apiKey, modelName);
        service.setEndpointMode(EndpointMode.NVIDIA_NIM);
        return service;
    }

    /**
     * Creates a live {@code AiClientService} targeting any OpenAI-compatible API address.
     */
    public static AiClientService forOpenAiCompatible(String baseUrl, String apiKey, String modelName) {
        return new AiClientService(baseUrl, apiKey, modelName);
    }

    public String sendPromptWithTools(String prompt) throws Exception {
        if (prompt == null) {
            throw new IllegalArgumentException("Prompt cannot be null");
        }

        if (placeholderMode) {
            return sendPlaceholderPrompt(prompt);
        }

        return sendLivePrompt(prompt);
    }

    private String sendPlaceholderPrompt(String prompt) throws InterruptedException {
        // LLM thinking simulation
        Thread.sleep(2000);

        if (prompt.equalsIgnoreCase("error")) {
            throw new RuntimeException("Simulated connection error to " + getActiveBaseUrl());
        }

        String mode = switch (endpointMode) {
            case NVIDIA_NIM -> "NVIDIA NIM Cloud";
            case LOCAL_LM_STUDIO -> "Local LM Studio (Saluki 27B)";
            case CUSTOM -> "Custom OpenAI-Compatible (" + getActiveBaseUrl() + ")";
        };

        String reply = "Summary generated via [" + mode + "] for prompt: \"" + prompt + "\"";
        recordExchange(prompt, reply);
        return this.lastSummary;
    }

    private String sendLivePrompt(String prompt) {
        OpenAIClient activeClient = getOrCreateClient();
        String modelName = resolveModelName(activeClient);

        ChatCompletionCreateParams.Builder paramsBuilder = ChatCompletionCreateParams.builder()
                .model(modelName);

        boolean hasSystemMessage = false;
        synchronized (session) {
            for (ChatMessage msg : session.getMessages()) {
                if ("system".equalsIgnoreCase(msg.getRole())) {
                    hasSystemMessage = true;
                    break;
                }
            }
            if (!hasSystemMessage && systemPrompt != null && !systemPrompt.isBlank()) {
                paramsBuilder.addSystemMessage(systemPrompt);
            }
            for (ChatMessage msg : session.getMessages()) {
                appendSessionMessage(paramsBuilder, msg);
            }
        }
        paramsBuilder.addUserMessage(prompt);

        ChatCompletion completion = activeClient.chat().completions().create(paramsBuilder.build());
        if (completion.choices().isEmpty()) {
            throw new IllegalStateException("No completion choices returned from " + getActiveBaseUrl());
        }

        ChatCompletionMessage message = completion.choices().get(0).message();
        String reply = message.content()
                .filter(content -> !content.isEmpty())
                .orElseGet(() -> message.refusal().orElse(""));

        recordExchange(prompt, reply);
        return this.lastSummary;
    }

    private void appendSessionMessage(ChatCompletionCreateParams.Builder builder, ChatMessage msg) {
        String role = msg.getRole().toLowerCase();
        switch (role) {
            case "system" -> builder.addSystemMessage(msg.getContent());
            case "user" -> builder.addUserMessage(msg.getContent());
            case "assistant" -> builder.addAssistantMessage(msg.getContent());
            case "tool" -> {
                if (msg.getToolCallId() != null && !msg.getToolCallId().isBlank()) {
                    builder.addMessage(ChatCompletionToolMessageParam.builder()
                            .toolCallId(msg.getToolCallId())
                            .content(msg.getContent())
                            .build());
                }
            }
            default -> builder.addUserMessage(msg.getContent());
        }
    }

    private void recordExchange(String prompt, String reply) {
        synchronized (session) {
            session.addMessage("user", prompt);
            session.addMessage("assistant", reply);
            session.setLastSummary(reply);
        }
        this.lastSummary = reply;
    }

    private synchronized OpenAIClient getOrCreateClient() {
        if (client != null) {
            return client;
        }

        String baseUrl = getActiveBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("No base URL configured for endpoint mode: " + endpointMode);
        }

        String apiKey = getActiveApiKey();
        if (endpointMode == EndpointMode.NVIDIA_NIM && (apiKey == null || apiKey.isBlank())) {
            throw new IllegalStateException(
                    "NVIDIA NIM API key is not configured. Call configureNvidiaNim(...) or set NVIDIA_API_KEY."
            );
        }
        if (apiKey == null || apiKey.isBlank()) {
            apiKey = endpointMode == EndpointMode.LOCAL_LM_STUDIO
                    ? DEFAULT_LOCAL_API_KEY
                    : DEFAULT_CUSTOM_API_KEY;
        }

        client = OpenAIOkHttpClient.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey)
                .timeout(requestTimeout)
                .build();
        return client;
    }

    private String resolveModelName(OpenAIClient activeClient) {
        String configured = getActiveModelName();
        if (configured != null && !configured.isBlank()) {
            return configured;
        }

        List<Model> models = activeClient.models().list().data();
        if (!models.isEmpty()) {
            return models.get(0).id();
        }

        throw new IllegalStateException(
                "No model configured and no models returned by " + getActiveBaseUrl()
                        + "/models. Configure a model explicitly or load a model in the server."
        );
    }

    /**
     * Queries {@code GET /models} on the currently active endpoint.
     */
    public List<String> listAvailableModels() {
        return getOrCreateClient().models().list().data().stream()
                .map(Model::id)
                .toList();
    }

    /**
     * Switches between NVIDIA NIM cloud ({@code true}) and local LM Studio ({@code false}).
     * Preserves the existing {@code placeholderMode} setting.
     */
    public synchronized void switchEndPoint(boolean useNimCloud) {
        this.useCloudFallback = useNimCloud;
        this.endpointMode = useNimCloud ? EndpointMode.NVIDIA_NIM : EndpointMode.LOCAL_LM_STUDIO;
        resetClient();
    }

    /**
     * Alias for {@link #switchEndPoint(boolean)} matching the UML naming convention.
     */
    public void switchEndpoint(boolean useNimCloud) {
        switchEndPoint(useNimCloud);
    }

    public synchronized void setEndpointMode(EndpointMode mode) {
        Objects.requireNonNull(mode, "Endpoint mode cannot be null");
        this.endpointMode = mode;
        this.useCloudFallback = (mode == EndpointMode.NVIDIA_NIM);
        resetClient();
    }

    public EndpointMode getEndpointMode() {
        return endpointMode;
    }

    public synchronized void setPlaceholderMode(boolean placeholderMode) {
        this.placeholderMode = placeholderMode;
    }

    public boolean isPlaceholderMode() {
        return placeholderMode;
    }

    public synchronized void configureLocalLmStudio(String baseUrl, String apiKey, String modelName) {
        this.localBaseUrl = normalizeBaseUrl(firstNonBlank(baseUrl, DEFAULT_LOCAL_BASE_URL));
        this.localApiKey = firstNonBlank(apiKey, DEFAULT_LOCAL_API_KEY);
        this.localModel = trimToNull(modelName);
        if (endpointMode == EndpointMode.LOCAL_LM_STUDIO) {
            resetClient();
        }
    }

    public synchronized void configureNvidiaNim(String apiKey, String modelName) {
        configureNvidiaNim(this.nimBaseUrl, apiKey, modelName);
    }

    public synchronized void configureNvidiaNim(String baseUrl, String apiKey, String modelName) {
        this.nimBaseUrl = normalizeBaseUrl(firstNonBlank(baseUrl, DEFAULT_NIM_BASE_URL));
        if (apiKey != null && !apiKey.isBlank()) {
            this.nimApiKey = apiKey.trim();
        }
        this.nimModel = firstNonBlank(modelName, this.nimModel, DEFAULT_NIM_MODEL);
        if (endpointMode == EndpointMode.NVIDIA_NIM) {
            resetClient();
        }
    }

    /**
     * Configures and selects a custom OpenAI-compatible API endpoint.
     */
    public synchronized void configureCustomEndpoint(String baseUrl, String apiKey, String modelName) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("Custom endpoint base URL cannot be null or blank");
        }
        this.customBaseUrl = normalizeBaseUrl(baseUrl);
        this.customApiKey = trimToNull(apiKey);
        this.customModel = trimToNull(modelName);
        this.endpointMode = EndpointMode.CUSTOM;
        this.useCloudFallback = false;
        resetClient();
    }

    public synchronized void setSystemPrompt(String systemPrompt) {
        this.systemPrompt = trimToNull(systemPrompt);
    }

    public synchronized String getSystemPrompt() {
        return systemPrompt;
    }

    public synchronized void setRequestTimeout(Duration timeout) {
        Objects.requireNonNull(timeout, "Timeout cannot be null");
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("Timeout must be positive");
        }
        this.requestTimeout = timeout;
        resetClient();
    }

    public synchronized Duration getRequestTimeout() {
        return requestTimeout;
    }

    public synchronized String getActiveBaseUrl() {
        return switch (endpointMode) {
            case LOCAL_LM_STUDIO -> localBaseUrl;
            case NVIDIA_NIM -> nimBaseUrl;
            case CUSTOM -> customBaseUrl;
        };
    }

    public synchronized String getActiveModelName() {
        return switch (endpointMode) {
            case LOCAL_LM_STUDIO -> localModel;
            case NVIDIA_NIM -> nimModel;
            case CUSTOM -> customModel;
        };
    }

    private String getActiveApiKey() {
        return switch (endpointMode) {
            case LOCAL_LM_STUDIO -> localApiKey;
            case NVIDIA_NIM -> nimApiKey;
            case CUSTOM -> customApiKey;
        };
    }

    public String getLastSummary() {
        return lastSummary;
    }

    public ConversationSession getSession() {
        return session;
    }

    private void resetClient() {
        if (client != null) {
            try {
                client.close();
            } finally {
                client = null;
            }
        }
    }

    @Override
    public synchronized void close() {
        resetClient();
    }

    private static String normalizeBaseUrl(String rawUrl) {
        String trimmed = rawUrl.trim();
        URI uri = URI.create(trimmed);
        String scheme = uri.getScheme();
        if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("Base URL must start with http:// or https://: " + rawUrl);
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.endsWith("/chat/completions")) {
            trimmed = trimmed.substring(0, trimmed.length() - "/chat/completions".length());
        }
        return trimmed;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            String trimmed = trimToNull(value);
            if (trimmed != null) {
                return trimmed;
            }
        }
        return null;
    }
}
