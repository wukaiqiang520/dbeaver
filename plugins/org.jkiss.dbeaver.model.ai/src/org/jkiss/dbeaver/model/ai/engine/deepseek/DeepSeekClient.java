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

import org.jkiss.code.NotNull;
import org.jkiss.dbeaver.DBException;
import org.jkiss.dbeaver.model.ai.engine.AIEngineResponseConsumer;
import org.jkiss.dbeaver.model.ai.engine.openai.OpenAIClientChat;
import org.jkiss.dbeaver.model.ai.engine.openai.OpenAIRequestFilter;
import org.jkiss.dbeaver.model.ai.engine.openai.dto.OAIResponsesRequest;
import org.jkiss.dbeaver.model.ai.engine.openai.dto.legacy.ChatCompletionRequest;
import org.jkiss.dbeaver.model.ai.engine.openai.dto.legacy.ChatMessage;
import org.jkiss.dbeaver.model.ai.utils.AIHttpUtils;
import org.jkiss.dbeaver.model.runtime.DBRProgressMonitor;
import org.jkiss.dbeaver.utils.GeneralUtils;
import org.jkiss.utils.HttpConstants;

import java.net.http.HttpRequest;
import java.util.List;
import java.util.function.Consumer;

/**
 * HTTP client for the DeepSeek OpenAI-compatible API.
 *
 * <p>DeepSeek only implements the legacy {@code /chat/completions} endpoint; it
 * does not expose the newer OpenAI {@code /responses} API. The inherited
 * non-streaming {@code createChatCompletion} from {@link OpenAIClientChat}
 * already targets the correct endpoint, so this subclass only overrides the
 * streaming variant — which in the parent class incorrectly posts to the
 * {@code /responses} URL inherited from {@code OpenAiClientBase}.</p>
 */
public class DeepSeekClient extends OpenAIClientChat {

    public DeepSeekClient(
        @NotNull String baseUrl,
        @NotNull List<HttpRequestFilter> requestFilters
    ) {
        super(baseUrl, requestFilters);
    }

    @NotNull
    public static DeepSeekClient createClient(@NotNull String baseUrl, @NotNull String token) {
        return new DeepSeekClient(baseUrl, List.of(new OpenAIRequestFilter(token)));
    }

    @Override
    public void createChatCompletionStream(
        @NotNull DBRProgressMonitor monitor,
        @NotNull OAIResponsesRequest completionRequest,
        @NotNull AIEngineResponseConsumer listener
    ) throws DBException {
        ChatCompletionRequest chatRequest = new ChatCompletionRequest();
        chatRequest.setMessages(completionRequest.input.stream().map(om -> new ChatMessage(
            om.role,
            om.content.getFirst().text,
            om.name
        )).toList());
        chatRequest.setModel(completionRequest.model);
        if (completionRequest.temperature != null) {
            chatRequest.setTemperature(completionRequest.temperature);
        }
        chatRequest.setStream(true);

        HttpRequest request = HttpRequest.newBuilder()
            .uri(AIHttpUtils.resolve(baseUrl, DeepSeekConstants.ENDPOINT_CHAT_COMPLETIONS))
            .header(HttpConstants.HEADER_USER_AGENT, GeneralUtils.getProductTitle())
            .POST(HttpRequest.BodyPublishers.ofString(serializeValue(chatRequest)))
            .timeout(timeout)
            .build();

        HttpRequest modifiedRequest = applyFilters(request);

        Consumer<String> stringConsumer = new DeepSeekStreamConsumer(listener);
        client.sendAsync(
            modifiedRequest,
            stringConsumer,
            listener::error,
            listener::completeBlock
        );
    }
}
