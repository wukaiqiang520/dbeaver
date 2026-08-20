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

import com.google.gson.annotations.SerializedName;
import org.jkiss.code.NotNull;
import org.jkiss.code.Nullable;
import org.jkiss.dbeaver.DBException;
import org.jkiss.dbeaver.model.ai.AIConfigurationProfile;
import org.jkiss.dbeaver.model.ai.engine.AIModel;
import org.jkiss.dbeaver.model.ai.engine.BaseAIEngineProperties;
import org.jkiss.dbeaver.model.ai.engine.openai.OpenAIBaseProperties;
import org.jkiss.dbeaver.model.ai.utils.AIUtils;
import org.jkiss.dbeaver.model.meta.IPropertyValueListProvider;
import org.jkiss.dbeaver.model.meta.Property;
import org.jkiss.dbeaver.model.meta.SecureProperty;
import org.jkiss.utils.CommonUtils;

import java.util.Map;

/**
 * Configuration properties for the DeepSeek AI engine.
 *
 * <p>DeepSeek exposes an OpenAI-compatible REST API, so this class implements
 * {@link OpenAIBaseProperties} to allow reusing the OpenAI client
 * infrastructure. Unlike {@code OpenAIProperties}, DeepSeek only supports API
 * token authentication (no ChatGPT account flow), so the configuration surface
 * is intentionally minimal: API token, optional custom base URL, model name
 * and context window size.</p>
 */
public class DeepSeekProperties extends BaseAIEngineProperties implements OpenAIBaseProperties {

    @Nullable
    @SerializedName(DeepSeekConstants.DEEPSEEK_BASE_URL)
    private String baseUrl;

    @Nullable
    @SecureProperty
    @SerializedName(DeepSeekConstants.DEEPSEEK_API_TOKEN)
    private String token;

    @Nullable
    @SerializedName(DeepSeekConstants.DEEPSEEK_MODEL)
    private String model;

    @Nullable
    @SerializedName(DeepSeekConstants.DEEPSEEK_CONTEXT_WINDOW_SIZE)
    private Integer contextWindowSize;

    @NotNull
    @Override
    @Property(order = 2)
    public String getBaseUrl() {
        if (baseUrl == null || baseUrl.isEmpty()) {
            return DeepSeekConstants.DEFAULT_BASE_URL;
        }
        return baseUrl;
    }

    public void setBaseUrl(@Nullable String baseUrl) {
        this.baseUrl = baseUrl;
    }

    @Nullable
    @Override
    @Property(order = 1, password = true, required = true)
    public String getToken() {
        return token;
    }

    public void setToken(@Nullable String token) {
        this.token = token;
    }

    @Nullable
    @Override
    @Property(order = 3, listProvider = DeepSeekModelListProvider.class)
    public String getModel() {
        return model;
    }

    public void setModel(@Nullable String model) {
        this.model = model;
    }

    @Override
    @Property(order = 4)
    public double getTemperature() {
        if (Double.isFinite(temperature) && temperature != AIUtils.DEFAULT_TEMPERATURE) {
            return temperature;
        }
        return DeepSeekModels.getModelByName(getModel())
            .map(AIModel::defaultTemperature)
            .orElse(AIUtils.DEFAULT_TEMPERATURE);
    }

    @Nullable
    @Override
    @Property(order = 6)
    public Integer getContextWindowSize() {
        if (contextWindowSize != null) {
            return contextWindowSize;
        }
        return DeepSeekModels.getModelByName(getModel())
            .map(AIModel::contextWindowSize)
            .orElse(null);
    }

    public void setContextWindowSize(@Nullable Integer contextWindowSize) {
        this.contextWindowSize = contextWindowSize;
    }

    @Override
    public boolean isValidConfiguration() {
        return !CommonUtils.isEmpty(token);
    }

    @Override
    public void resolveSecrets(@NotNull AIConfigurationProfile profile) throws DBException {
        if (token == null) {
            token = AIUtils.getSecretValueOrDefault(profile, DeepSeekConstants.DEEPSEEK_API_TOKEN, token);
        }
    }

    @Override
    public void saveSecrets(@NotNull AIConfigurationProfile profile) throws DBException {
        AIUtils.setSecretValue(profile, DeepSeekConstants.DEEPSEEK_API_TOKEN, token);
    }

    @Override
    public void deleteSecrets(@NotNull AIConfigurationProfile profile) throws DBException {
        AIUtils.deleteSecretValue(profile, DeepSeekConstants.DEEPSEEK_API_TOKEN);
    }

    /**
     * Provides the list of known DeepSeek model names for the property editor,
     * while still allowing the user to enter a custom model identifier returned
     * by the live {@code /models} endpoint of a DeepSeek-compatible deployment.
     */
    public static class DeepSeekModelListProvider implements IPropertyValueListProvider<DeepSeekProperties> {

        @Override
        public boolean allowCustomValue() {
            return true;
        }

        @Nullable
        @Override
        public Object[] getPossibleValues(DeepSeekProperties object) {
            return DeepSeekModels.KNOWN_MODELS.entrySet().stream()
                .map(Map.Entry::getKey)
                .toArray();
        }
    }
}
