package com.project.tools;

import com.project.exceptions.ToolExecutionException;
import com.project.storage.FileAccessManager;

import java.util.Map;

/**
 * AI Tool that safely reads file content from the sandboxed workspace via FileAccessManager.
 */
public class ReadFileTool extends AbstractTool {

    private final FileAccessManager fileManager;

    public ReadFileTool(FileAccessManager fm) {
        super("read_file", "Reads the UTF-8 text content of a file located inside the workspace.");
        this.fileManager = fm;
    }

    @Override
    public Map<String, String> getParameterSchema() {
        return Map.of(
                "relPath", "string (Required: relative path to the file inside the workspace, e.g. 'docs/notes.txt')"
        );
    }

    @Override
    public String execute(Map<String, Object> args) throws ToolExecutionException {
        String relPath = requireStringArg(args, "relPath");
        try {
            String content = fileManager.readFileSafely(relPath);
            logExecution("SUCCESS - Read file: " + relPath);
            return content;
        } catch (Exception e) {
            logExecution("FAILED - " + e.getMessage());
            throw new ToolExecutionException(this.name, "Failed to read file '" + relPath + "': " + e.getMessage(), e);
        }
    }
}
