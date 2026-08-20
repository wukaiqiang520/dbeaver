/*
 * DBeaver - Universal Database Manager
 * Copyright (C) 2010-2026 DBeaver Corp and others
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.jkiss.dbeaver.model.ai.engine.deepseek;

/**
 * DeepSeek AI engine constants.
 *
 * <p>DeepSeek provides an OpenAI-compatible REST API, but only the legacy
 * {@code /chat/completions} endpoint is supported (the newer OpenAI
 * {@code /responses} endpoint is not available). Use these constants instead
 * of {@code OpenAIConstants} when referring to DeepSeek-specific identifiers.</p>
 */
public class DeepSeekConstants {

    public static final String DEEPSEEK_ENGINE = "deepseek";

    /**
     * Default DeepSeek API endpoint. The OpenAI-compatible chat completions
     * API is exposed under this base URL.
     */
    public static final String DEFAULT_BASE_URL = "https://api.deepseek.com/v1/";

    // Secret / preference keys
    public static final String DEEPSEEK_API_TOKEN = "deepseek.token";
    public static final String DEEPSEEK_BASE_URL = "deepseek.base_url";
    public static final String DEEPSEEK_MODEL = "deepseek.model";
    public static final String DEEPSEEK_CONTEXT_WINDOW_SIZE = "deepseek.contextWindowSize";
    public static final String DEEPSEEK_TEMPERATURE = "deepseek.model.temperature";
    public static final String DEEPSEEK_LOG_QUERY = "deepseek.log.query";
    public static final String DEEPSEEK_TIMEOUT = "deepseek.timeout";

    // Chat Completions endpoint (DeepSeek only supports the legacy OpenAI chat completions API)
    public static final String ENDPOINT_CHAT_COMPLETIONS = "chat/completions";

    private DeepSeekConstants() {
    }
}
