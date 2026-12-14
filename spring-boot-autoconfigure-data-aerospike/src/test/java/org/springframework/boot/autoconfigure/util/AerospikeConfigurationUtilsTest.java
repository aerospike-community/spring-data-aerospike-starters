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

package org.springframework.boot.autoconfigure.util;

import com.aerospike.client.policy.ClientPolicy;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.aerospike.AerospikeProperties;
import org.springframework.boot.autoconfigure.aerospike.ClientPolicyCustomizer;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AerospikeConfigurationUtils}.
 */
public class AerospikeConfigurationUtilsTest {

    private static AerospikeProperties bind(Map<String, String> properties) {
        return new Binder(new MapConfigurationPropertySource(properties))
                .bind("spring.aerospike", AerospikeProperties.class)
                .orElseGet(AerospikeProperties::new);
    }

    private static ClientPolicy clientPolicy(Map<String, String> properties) {
        return AerospikeConfigurationUtils.getClientPolicyConfig(new ClientPolicy(), bind(properties));
    }

    /**
     * Applies the {@link ClientPolicyCustomizer} beans declared in the given configuration classes.
     */
    private static ClientPolicy clientPolicy(Map<String, String> properties, Class<?>... customizerConfigurations) {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(
                customizerConfigurations)) {
            ObjectProvider<ClientPolicyCustomizer> customizers = context.getBeanProvider(ClientPolicyCustomizer.class);
            return AerospikeConfigurationUtils.getClientPolicyConfig(new ClientPolicy(), bind(properties), customizers);
        }
    }

    @Test
    public void batchWriteSendKeyIsMapped() {
        ClientPolicy policy = clientPolicy(Map.of("spring.aerospike.batch-write.send-key", "true"));

        assertThat(policy.batchWritePolicyDefault.sendKey).isTrue();
        assertThat(policy.batchDeletePolicyDefault.sendKey).isFalse();
        assertThat(policy.batchUDFPolicyDefault.sendKey).isFalse();
    }

    @Test
    public void batchDeleteSendKeyIsMapped() {
        ClientPolicy policy = clientPolicy(Map.of("spring.aerospike.batch-delete.send-key", "true"));

        assertThat(policy.batchDeletePolicyDefault.sendKey).isTrue();
        assertThat(policy.batchWritePolicyDefault.sendKey).isFalse();
        assertThat(policy.batchUDFPolicyDefault.sendKey).isFalse();
    }

    @Test
    public void batchUdfSendKeyIsMapped() {
        ClientPolicy policy = clientPolicy(Map.of("spring.aerospike.batch-udf.send-key", "true"));

        assertThat(policy.batchUDFPolicyDefault.sendKey).isTrue();
        assertThat(policy.batchWritePolicyDefault.sendKey).isFalse();
        assertThat(policy.batchDeletePolicyDefault.sendKey).isFalse();
    }

    @Test
    public void batchPoliciesDurableDeleteStillMapped() {
        ClientPolicy policy = clientPolicy(Map.of(
                "spring.aerospike.batch-write.durable-delete", "true",
                "spring.aerospike.batch-delete.durable-delete", "true",
                "spring.aerospike.batch-udf.durable-delete", "true"));

        assertThat(policy.batchWritePolicyDefault.durableDelete).isTrue();
        assertThat(policy.batchDeletePolicyDefault.durableDelete).isTrue();
        assertThat(policy.batchUDFPolicyDefault.durableDelete).isTrue();
    }

    @Test
    public void batchPoliciesSendKeyAndDurableDeleteTogether() {
        ClientPolicy policy = clientPolicy(Map.of(
                "spring.aerospike.batch-write.send-key", "true",
                "spring.aerospike.batch-delete.durable-delete", "true"));

        assertThat(policy.batchWritePolicyDefault.sendKey).isTrue();
        assertThat(policy.batchWritePolicyDefault.durableDelete).isFalse();
        assertThat(policy.batchDeletePolicyDefault.durableDelete).isTrue();
        assertThat(policy.batchDeletePolicyDefault.sendKey).isFalse();
    }

    @Test
    public void batchPoliciesUnsetPropertiesKeepDefaults() {
        ClientPolicy policy = clientPolicy(Map.of());

        assertThat(policy.batchWritePolicyDefault.durableDelete).isFalse();
        assertThat(policy.batchWritePolicyDefault.sendKey).isFalse();
        assertThat(policy.batchDeletePolicyDefault.durableDelete).isFalse();
        assertThat(policy.batchDeletePolicyDefault.sendKey).isFalse();
        assertThat(policy.batchUDFPolicyDefault.durableDelete).isFalse();
        assertThat(policy.batchUDFPolicyDefault.sendKey).isFalse();
    }

    @Test
    public void customizerSeesPropertiesAndOverridesThem() {
        AtomicReference<String> seenClusterName = new AtomicReference<>();
        AtomicInteger invocations = new AtomicInteger();
        ClientPolicyCustomizer customizer = policy -> {
            invocations.incrementAndGet();
            seenClusterName.set(policy.clusterName);
            policy.clusterName = "fromCustomizer";
        };
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(ClientPolicyCustomizer.class, () -> customizer);
            context.refresh();

            ClientPolicy policy = AerospikeConfigurationUtils.getClientPolicyConfig(new ClientPolicy(),
                    bind(Map.of("spring.aerospike.cluster-name", "fromProps")),
                    context.getBeanProvider(ClientPolicyCustomizer.class));

            assertThat(seenClusterName.get()).isEqualTo("fromProps");
            assertThat(invocations.get()).isEqualTo(1);
            assertThat(policy.clusterName).isEqualTo("fromCustomizer");
        }
    }

    @Test
    public void customizersAreAppliedInAnnotationOrderAndUnorderedLast() {
        ClientPolicy policy = clientPolicy(Map.of("spring.aerospike.cluster-name", "base"),
                UnsortedCustomizersConfiguration.class);

        assertThat(policy.clusterName).isEqualTo("baseABC");
    }

    @Test
    public void customizersAreOrderedByOrderedInterface() {
        ClientPolicy policy = clientPolicy(Map.of("spring.aerospike.cluster-name", "base"),
                OrderedInterfaceCustomizersConfiguration.class);

        assertThat(policy.clusterName).isEqualTo("baseOA");
    }

    @Test
    public void noCustomizersLeavesPolicyUnchanged() {
        Map<String, String> properties = Map.of(
                "spring.aerospike.cluster-name", "base",
                "spring.aerospike.batch-write.durable-delete", "true");

        ClientPolicy withProvider = clientPolicy(properties, EmptyConfiguration.class);
        ClientPolicy withoutProvider = clientPolicy(properties);

        assertThat(withProvider.clusterName).isEqualTo(withoutProvider.clusterName).isEqualTo("base");
        assertThat(withProvider.batchWritePolicyDefault.durableDelete)
                .isEqualTo(withoutProvider.batchWritePolicyDefault.durableDelete).isTrue();
    }

    private static ClientPolicyCustomizer appending(String suffix) {
        return policy -> policy.clusterName += suffix;
    }

    @Configuration
    static class UnsortedCustomizersConfiguration {

        @Bean
        @Order(20)
        ClientPolicyCustomizer second() {
            return appending("B");
        }

        @Bean
        @Order(10)
        ClientPolicyCustomizer first() {
            return appending("A");
        }

        @Bean
        ClientPolicyCustomizer unordered() {
            return appending("C");
        }
    }

    @Configuration
    static class OrderedInterfaceCustomizersConfiguration {

        @Bean
        @Order(10)
        ClientPolicyCustomizer annotationOrdered() {
            return appending("A");
        }

        @Bean
        ClientPolicyCustomizer interfaceOrdered() {
            return new OrderedCustomizer();
        }
    }

    static class OrderedCustomizer implements ClientPolicyCustomizer, Ordered {

        @Override
        public void customize(ClientPolicy clientPolicy) {
            clientPolicy.clusterName += "O";
        }

        @Override
        public int getOrder() {
            return 5;
        }
    }

    @Configuration
    static class EmptyConfiguration {
    }
}
