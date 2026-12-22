package com.project.tools;

import com.project.exceptions.ToolExecutionException;
import com.project.storage.FileAccessManager;

import java.util.List;
import java.util.Map;

/**
 * AI Tool that lists all allowed files within the sandboxed workspace directory.
 */
public class ListFilesTool extends AbstractTool {

    private final FileAccessManager fileManager;

    public ListFilesTool(FileAccessManager fm) {
        super("list_files", "Lists all accessible files in the workspace directory.");
        this.fileManager = fm;
    }

    @Override
    public Map<String, String> getParameterSchema() {
        return Map.of();
    }

    @Override
    public String execute(Map<String, Object> args) throws ToolExecutionException {
        try {
            List<String> files = fileManager.listWorkspaceFiles();
            logExecution("SUCCESS - Listed " + files.size() + " files");
            if (files.isEmpty()) {
                return "Workspace is currently empty or contains no files with allowed extensions.";
            }
            return String.join("\n", files);
        } catch (Exception e) {
            logExecution("FAILED - " + e.getMessage());
            throw new ToolExecutionException(this.name, "Unable to list workspace files: " + e.getMessage(), e);
        }
    }
}
