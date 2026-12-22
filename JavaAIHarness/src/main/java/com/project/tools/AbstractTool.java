package com.project.tools;

import com.project.exceptions.ToolExecutionException;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Base template for AI tools providing shared argument validation and audit logging.
 */
public abstract class AbstractTool implements Tool {

    protected final String name;
    protected final String description;

    protected AbstractTool(String name, String desc) {
        this.name = name;
        this.description = desc;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getDescription() {
        return description;
    }

    protected String requireStringArg(Map<String, Object> args, String key) throws ToolExecutionException {
        if (args == null || !args.containsKey(key) || args.get(key) == null) {
            throw new ToolExecutionException(this.name, "Missing required argument: '" + key + "'");
        }
        String value = String.valueOf(args.get(key)).trim();
        if (value.isEmpty()) {
            throw new ToolExecutionException(this.name, "Argument '" + key + "' cannot be blank.");
        }
        return value;
    }

    protected void logExecution(String status) {
        System.out.printf("[%s] [TOOL: %s] Status: %s%n", LocalDateTime.now(), this.name, status);
    }
}
