package com.project.storage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Enforces sandboxed file I/O within a designated workspace root directory.
 * Prevents path traversal attacks, restricts file extensions, and caps file size.
 */
public class FileAccessManager {

    public static final long MAX_FILE_BYTES = 150_000L;

    private final Path workspaceRoot;
    private final Set<String> allowedExtensions;

    public FileAccessManager(Path workspaceRoot, Set<String> allowedExtensions) {
        this.workspaceRoot = workspaceRoot.toAbsolutePath().normalize();
        this.allowedExtensions = allowedExtensions.stream()
                .map(ext -> ext.startsWith(".") ? ext.toLowerCase() : "." + ext.toLowerCase())
                .collect(Collectors.toUnmodifiableSet());
    }

    public String readFileSafely(String relPath) throws IOException {
        Path validatedPath = validatePath(relPath);

        if (!Files.exists(validatedPath) || !Files.isRegularFile(validatedPath)) {
            throw new IOException("Target file does not exist or is not a regular file: " + relPath);
        }

        long fileSize = Files.size(validatedPath);
        if (fileSize > MAX_FILE_BYTES) {
            throw new IOException(String.format(
                    "File size (%d bytes) exceeds maximum allowed limit (%d bytes).",
                    fileSize, MAX_FILE_BYTES));
        }

        return Files.readString(validatedPath, StandardCharsets.UTF_8);
    }

    public List<String> listWorkspaceFiles() throws IOException {
        if (!Files.exists(workspaceRoot)) {
            return List.of();
        }

        try (Stream<Path> walk = Files.walk(workspaceRoot)) {
            return walk.filter(Files::isRegularFile)
                    .filter(this::hasAllowedExtension)
                    .map(path -> workspaceRoot.relativize(path).toString().replace('\\', '/'))
                    .sorted()
                    .collect(Collectors.toList());
        }
    }

    private Path validatePath(String relPath) {
        if (relPath == null || relPath.isBlank()) {
            throw new SecurityException("Relative file path cannot be null or blank.");
        }

        Path resolved = workspaceRoot.resolve(relPath).normalize();

        if (!resolved.startsWith(workspaceRoot)) {
            throw new SecurityException("Path traversal attempt blocked: " + relPath);
        }

        if (!hasAllowedExtension(resolved)) {
            throw new SecurityException("File extension is not permitted for path: " + relPath);
        }

        return resolved;
    }

    private boolean hasAllowedExtension(Path path) {
        if (allowedExtensions.isEmpty()) {
            return true;
        }
        String fileName = path.getFileName().toString().toLowerCase();
        return allowedExtensions.stream().anyMatch(fileName::endsWith);
    }

    public Path getWorkspaceRoot() {
        return workspaceRoot;
    }
}
