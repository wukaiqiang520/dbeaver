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
import org.jkiss.code.Nullable;
import org.jkiss.dbeaver.DBException;
import org.jkiss.dbeaver.model.ai.AIFunctionCall;
import org.jkiss.dbeaver.model.ai.AIMessageType;
import org.jkiss.dbeaver.model.ai.AIUsage;
import org.jkiss.dbeaver.model.ai.engine.AIEngine;
import org.jkiss.dbeaver.model.ai.engine.AIEngineRequest;
import org.jkiss.dbeaver.model.ai.engine.AIEngineResponse;
import org.jkiss.dbeaver.model.ai.engine.AIEngineResponseConsumer;
import org.jkiss.dbeaver.model.ai.engine.AIModel;
import org.jkiss.dbeaver.model.ai.engine.BaseCompletionEngine;
import org.jkiss.dbeaver.model.ai.engine.openai.OpenAiUtils;
import org.jkiss.dbeaver.model.ai.engine.openai.dto.OAIMessage;
import org.jkiss.dbeaver.model.ai.engine.openai.dto.OAIModel;
import org.jkiss.dbeaver.model.ai.engine.openai.dto.OAIResponsesRequest;
import org.jkiss.dbeaver.model.ai.engine.openai.dto.OAIResponsesResponse;
import org.jkiss.dbeaver.model.ai.internal.AIMessages;
import org.jkiss.dbeaver.model.ai.utils.DisposableLazyValue;
import org.jkiss.dbeaver.model.runtime.DBRProgressMonitor;

import java.util.List;

/**
 * DBeaver AI engine backed by the DeepSeek OpenAI-compatible API.
 *
 * <p>DeepSeek exposes an OpenAI-compatible REST surface, but only the legacy
 * {@code /chat/completions} endpoint (the newer OpenAI {@code /responses} API
 * is not implemented). This engine therefore delegates HTTP transport to
 * {@link DeepSeekClient} (which extends {@code OpenAIClientChat} and only
 * overrides the streaming path to target the correct endpoint), and reuses
 * {@link OpenAiUtils#createOpenAiRequest} to translate DBeaver's
 * {@link AIEngineRequest} into the shared {@code OAIResponsesRequest} DTO.</p>
 *
 * <p>Function calling is currently disabled at the extension-point level
 * ({@code supportsFunctions="false"} in {@code plugin.xml}), so the engine
 * does not pass tool descriptors to the API. The model is expected to produce
 * SQL directly from the schema context provided in the system prompt, the
 * same strategy used by the GitHub Copilot engine integration.</p>
 */
public class DeepSeekEngine extends BaseCompletionEngine<DeepSeekProperties> implements AIEngine<DeepSeekProperties> {

    protected final DisposableLazyValue<DeepSeekClient, DBException> client = new DisposableLazyValue<>() {
        @NotNull
        @Override
        protected DeepSeekClient initialize() throws DBException {
            DeepSeekClient newClient = createClient();
            newClient.setTimeout(properties.getTimeout());
            return newClient;
        }

        @Override
        protected void onDispose(@NotNull DeepSeekClient disposedValue) {
            disposedValue.close();
        }
    };

    public DeepSeekEngine(@NotNull DeepSeekProperties properties) {
        super(properties);
    }

    @NotNull
    @Override
    public List<AIModel> getModels(@NotNull DBRProgressMonitor monitor) throws DBException {
        return client.getInstance().getModels(monitor)
            .stream()
            .map(model -> new AIModel(
                model.id(),
                DeepSeekModels.getModelByName(model.id())
                    .map(AIModel::contextWindowSize)
                    .orElse(null),
                DeepSeekModels.detectModelFeatures(model.id())
            ))
            .toList();
    }

    @NotNull
    @Override
    public AIEngineResponse requestCompletion(
        @NotNull DBRProgressMonitor monitor,
        @NotNull AIEngineRequest request
    ) throws DBException {
        OAIResponsesRequest oaiRequest = createRequest(request);
        OAIResponsesResponse completionResult = client.getInstance().createChatCompletion(monitor, oaiRequest);

        // DeepSeek chat completions never emit reasoning messages, but the filter is cheap and defensive.
        List<OAIMessage> messages = completionResult.output.stream()
            .filter(msg -> !OAIMessage.TYPE_FUNCTION_REASONING.equals(msg.type))
            .toList();
        AIUsage usage = completionResult.getAIUsage();
        if (messages.isEmpty()) {
            return new AIEngineResponse(
                AIMessageType.ASSISTANT,
                List.of(AIMessages.ai_empty_engine_response),
                usage
            );
        }
        OAIMessage message = messages.getFirst();
        if (OAIMessage.TYPE_FUNCTION_CALL.equals(message.type)) {
            // Defensive: should not happen with supportsFunctions=false, but keep parity with OpenAIEngine.
            AIFunctionCall fc = OpenAiUtils.createFunctionCall(message);
            return new AIEngineResponse(fc, usage);
        }
        List<String> choices = messages.stream()
            .map(OAIMessage::getFullText)
            .toList();
        return new AIEngineResponse(AIMessageType.ASSISTANT, choices, usage);
    }

    @Override
    public void requestCompletionStream(
        @NotNull DBRProgressMonitor monitor,
        @NotNull AIEngineRequest request,
        @NotNull AIEngineResponseConsumer listener
    ) throws DBException {
        OAIResponsesRequest oaiRequest = createRequest(request);
        oaiRequest.stream = true;
        client.getInstance().createChatCompletionStream(monitor, oaiRequest, listener);
    }

    @Override
    public int getContextWindowSize(@NotNull DBRProgressMonitor monitor) throws DBException {
        Integer contextWindowSize = properties.getContextWindowSize();
        if (contextWindowSize != null) {
            return contextWindowSize;
        }
        throw new DBException("Context window size is not set for the model: " + model());
    }

    @Override
    public void close() throws DBException {
        client.dispose();
    }

    @NotNull
    private OAIResponsesRequest createRequest(@NotNull AIEngineRequest request) throws DBException {
        return OpenAiUtils.createOpenAiRequest(request, model(), temperature());
    }

    @Nullable
    protected String model() throws DBException {
        return properties.getModel();
    }

    protected double temperature() throws DBException {
        return properties.getTemperature();
    }

    @NotNull
    protected DeepSeekClient createClient() throws DBException {
        String token = properties.getToken();
        if (token == null || token.isEmpty()) {
            throw new DBException("DeepSeek API token is not set");
        }
        String baseUrl = properties.getBaseUrl();
        if (baseUrl == null || baseUrl.isEmpty()) {
            baseUrl = DeepSeekConstants.DEFAULT_BASE_URL;
        }
        return DeepSeekClient.createClient(baseUrl, token);
    }
}
