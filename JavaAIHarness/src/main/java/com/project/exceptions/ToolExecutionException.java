package com.project.exceptions;

/**
 * Checked exception thrown when an AI tool fails during validation or execution.
 */
public class ToolExecutionException extends Exception {

    private final String toolName;

    public ToolExecutionException(String tool, String msg) {
        super(msg);
        this.toolName = tool;
    }

    public ToolExecutionException(String tool, String msg, Throwable cause) {
        super(msg, cause);
        this.toolName = tool;
    }

    public String getToolName() {
        return toolName;
    }
}
