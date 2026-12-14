/*
 * Copyright 2025 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.boot.autoconfigure.aerospike;

import com.aerospike.client.policy.ClientPolicy;

/**
 * Callback interface for customizing the {@link ClientPolicy} used by the Aerospike starters.
 * <p>
 * Beans of this type are applied after the {@link ClientPolicy} was populated from {@link AerospikeProperties},
 * so they can override any value, in {@link org.springframework.core.annotation.Order @Order}/
 * {@link org.springframework.core.Ordered} order (lower values first, unordered beans last).
 * <p>
 * Customizers are applied to the auto-configured {@link ClientPolicy} of the client starters and to the
 * {@link ClientPolicy} built by the data starters. They may be invoked more than once and should be idempotent.
 */
@FunctionalInterface
public interface ClientPolicyCustomizer {

    /**
     * Customize the given {@link ClientPolicy}.
     *
     * @param clientPolicy the policy to customize
     */
    void customize(ClientPolicy clientPolicy);
}
