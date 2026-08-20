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
import org.jkiss.dbeaver.model.ai.engine.AIModel;
import org.jkiss.dbeaver.model.ai.engine.AIModelFeature;
import org.jkiss.dbeaver.model.ai.utils.AIUtils;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Catalog of DeepSeek models known to DBeaver.
 *
 * <p>DeepSeek currently exposes two public chat models through the
 * OpenAI-compatible API:</p>
 * <ul>
 *     <li>{@code deepseek-chat} — DeepSeek-V3 general purpose chat model</li>
 *     <li>{@code deepseek-reasoner} — DeepSeek-R1 reasoning model</li>
 * </ul>
 * <p>Both models expose a 64K context window and support streaming. The actual
 * context window reported by the API may be smaller than the model maximum; the
 * value declared here is used only as a fallback when the user has not set a
 * value explicitly in the engine configuration.</p>
 */
public final class DeepSeekModels {

    private DeepSeekModels() {
    }

    public static final Map<String, AIModel> KNOWN_MODELS = AIUtils.modelMap(
        new AIModel("deepseek-chat", 64_000, Set.of(AIModelFeature.CHAT, AIModelFeature.STREAMING)),
        new AIModel("deepseek-reasoner", 64_000, Set.of(AIModelFeature.CHAT, AIModelFeature.STREAMING))
    );

    /**
     * Looks up a known model by name (case-insensitive, with progressive
     * prefix matching inherited from {@link AIUtils#getModelByName}).
     */
    @NotNull
    public static Optional<AIModel> getModelByName(@Nullable String modelName) {
        return AIUtils.getModelByName(KNOWN_MODELS, modelName);
    }

    /**
     * Detects feature set for the given model. Unknown models are assumed to
     * support chat and streaming (DeepSeek's default behavior for new chat
     * models published under the {@code deepseek-} prefix).
     */
    @NotNull
    public static Set<AIModelFeature> detectModelFeatures(@NotNull String modelName) {
        AIModel knownModel = KNOWN_MODELS.get(modelName.toLowerCase(Locale.ROOT));
        if (knownModel != null) {
            return knownModel.features();
        }
        return Set.of(AIModelFeature.CHAT, AIModelFeature.STREAMING);
    }
}
