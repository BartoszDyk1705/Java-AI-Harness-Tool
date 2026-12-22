package com.project.storage;

import com.project.ai.ConversationSession;

import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Handles binary Java serialization (.ser) and deserialization of ConversationSession state.
 */
public class SessionSerializer {

    public void saveSession(ConversationSession session, Path file) throws IOException {
        if (session == null) {
            throw new IllegalArgumentException("ConversationSession cannot be null.");
        }
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        try (OutputStream fos = Files.newOutputStream(file);
             ObjectOutputStream oos = new ObjectOutputStream(fos)) {
            oos.writeObject(session);
        }
    }

    public ConversationSession loadSession(Path file) throws IOException, ClassNotFoundException {
        if (!Files.exists(file)) {
            throw new IOException("Session file not found: " + file);
        }
        try (InputStream fis = Files.newInputStream(file);
             ObjectInputStream ois = new ObjectInputStream(fis)) {
            Object obj = ois.readObject();
            if (obj instanceof ConversationSession session) {
                return session;
            }
            throw new IOException("Deserialized object is not a valid ConversationSession.");
        }
    }
}
