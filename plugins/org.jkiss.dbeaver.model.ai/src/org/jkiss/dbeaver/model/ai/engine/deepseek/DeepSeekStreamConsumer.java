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

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import org.jkiss.code.NotNull;
import org.jkiss.code.Nullable;
import org.jkiss.dbeaver.DBException;
import org.jkiss.dbeaver.Log;
import org.jkiss.dbeaver.model.ai.engine.AIEngineResponseChunk;
import org.jkiss.dbeaver.model.ai.engine.AIEngineResponseConsumer;
import org.jkiss.dbeaver.model.data.json.JSONUtils;
import org.jkiss.utils.CommonUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Parses a streaming Server-Sent-Events response from the OpenAI-compatible
 * {@code /chat/completions} endpoint exposed by DeepSeek.
 *
 * <p>The expected wire format is:</p>
 * <pre>
 *   data: {"id":"...","object":"chat.completion.chunk","choices":[{"index":0,"delta":{"content":"Hello"},"finish_reason":null}]}
 *
 *   data: {"id":"...","object":"chat.completion.chunk","choices":[{"index":0,"delta":{"content":" world"},"finish_reason":null}]}
 *
 *   data: [DONE]
 * </pre>
 *
 * <p>This is the standard OpenAI chat-completions streaming format (as opposed
 * to the Responses API streaming format handled by {@code OpenAiAPIStreamConsumer}),
 * and is what DeepSeek emits when {@code stream:true} is requested.</p>
 */
public class DeepSeekStreamConsumer implements Consumer<String> {

    private static final Log log = Log.getLog(DeepSeekStreamConsumer.class);

    protected static final Gson GSON = JSONUtils.GSON;

    public static final String DATA_EVENT = "data: ";
    public static final String DONE_EVENT = "[DONE]";

    private final AIEngineResponseConsumer listener;

    public DeepSeekStreamConsumer(@NotNull AIEngineResponseConsumer listener) {
        this.listener = listener;
    }

    @Override
    public void accept(@Nullable String event) {
        if (CommonUtils.isEmpty(event)) {
            return;
        }
        if (!event.startsWith(DATA_EVENT)) {
            // Skip keep-alive comments (": ..."), "event: ..." lines and any other non-data framing.
            return;
        }

        String data = event.substring(DATA_EVENT.length()).trim();
        if (DONE_EVENT.equals(data)) {
            // Stream terminator; the HTTP layer will invoke the completion handler.
            return;
        }

        try {
            JsonElement root = GSON.fromJson(data, JsonElement.class);
            if (root == null || !root.isJsonObject()) {
                return;
            }

            if (root.getAsJsonObject().has("error")) {
                JsonElement err = root.getAsJsonObject().get("error");
                String message;
                if (err != null && err.isJsonObject() && err.getAsJsonObject().has("message")) {
                    message = err.getAsJsonObject().get("message").getAsString();
                } else {
                    message = data;
                }
                listener.error(new DBException("DeepSeek stream error: " + message));
                return;
            }

            List<String> deltas = new ArrayList<>();
            if (root.getAsJsonObject().has("choices")) {
                JsonElement choices = root.getAsJsonObject().get("choices");
                if (choices != null && choices.isJsonArray()) {
                    for (JsonElement choiceEl : choices.getAsJsonArray()) {
                        if (!choiceEl.isJsonObject()) {
                            continue;
                        }
                        JsonElement delta = choiceEl.getAsJsonObject().get("delta");
                        if (delta != null && delta.isJsonObject()) {
                            JsonElement content = delta.getAsJsonObject().get("content");
                            if (content != null
                                && content.isJsonPrimitive()
                                && !content.getAsString().isEmpty()
                            ) {
                                deltas.add(content.getAsString());
                            }
                        }
                    }
                }
            }

            if (!deltas.isEmpty()) {
                listener.nextChunk(new AIEngineResponseChunk(deltas));
            }
        } catch (Exception e) {
            // Do not fail the whole stream on a single malformed chunk; just log it.
            log.debug("Failed to parse DeepSeek stream chunk: " + event, e);
        }
    }
}
