package com.project.tools;

import com.project.exceptions.ToolExecutionException;
import java.util.Map;

/**
 * Contract for all callable tools exposed to the AI model.
 */
public interface Tool {

    String getName();

    String getDescription();

    Map<String, String> getParameterSchema();

    String execute(Map<String, Object> args) throws ToolExecutionException;
}
