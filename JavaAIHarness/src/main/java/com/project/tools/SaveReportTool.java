package com.project.tools;

import com.project.exceptions.ToolExecutionException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * AI Tool that saves generated Markdown or text reports into the designated reports directory.
 */
public class SaveReportTool extends AbstractTool {

    private final Path reportsDir;

    public SaveReportTool(Path reportsDir) {
        super("save_report", "Saves a generated analysis or summary report to the reports directory.");
        this.reportsDir = reportsDir.toAbsolutePath().normalize();
    }

    @Override
    public Map<String, String> getParameterSchema() {
        return Map.of(
                "fileName", "string (Required: report filename, e.g. 'audit_report.md')",
                "content", "string (Required: full text or markdown body of the report)"
        );
    }

    @Override
    public String execute(Map<String, Object> args) throws ToolExecutionException {
        String fileName = requireStringArg(args, "fileName");
        String content = requireStringArg(args, "content");

        try {
            Files.createDirectories(reportsDir);
            Path targetFile = reportsDir.resolve(fileName).normalize();

            if (!targetFile.startsWith(reportsDir)) {
                throw new SecurityException("Path traversal blocked when saving report: " + fileName);
            }

            Files.writeString(targetFile, content, StandardCharsets.UTF_8);
            logExecution("SUCCESS - Saved report to " + targetFile.getFileName());
            return "Report successfully saved to: " + reportsDir.relativize(targetFile);
        } catch (IOException | SecurityException e) {
            logExecution("FAILED - " + e.getMessage());
            throw new ToolExecutionException(this.name, "Failed to save report '" + fileName + "': " + e.getMessage(), e);
        }
    }
}
