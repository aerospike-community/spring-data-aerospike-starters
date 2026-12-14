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

package org.springframework.boot.aerospike.reactive.data;

import com.aerospike.client.async.NioEventLoops;
import com.aerospike.client.policy.ClientPolicy;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.aerospike.AerospikeProperties;
import org.springframework.boot.autoconfigure.aerospike.ClientPolicyCustomizer;
import org.springframework.boot.autoconfigure.data.aerospike.AerospikeDataProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.mock.env.MockEnvironment;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests of the {@link ClientPolicy} built by {@link AerospikeReactiveDataConfiguration}. No Aerospike cluster is required: only
 * {@code getClientPolicy()} is invoked, the client is never created.
 */
public class AerospikeReactiveDataConfigurationClientPolicyTest {

    private static final String PREFIX = "spring.aerospike.";

    /**
     * Builds the {@link ClientPolicy} the way the Spring context does (properties bound, fields autowired) and
     * passes it to the assertions; the policy's event loops are closed afterwards.
     * {@link ClientPolicyCustomizer} beans are taken from the given configuration classes.
     */
    private static void withClientPolicy(Map<String, String> properties, PolicyAssertions assertions,
                                         Class<?>... customizerConfigurations) throws Exception {
        withClientPolicyInContext(properties, assertions, context -> {
            if (customizerConfigurations.length > 0) {
                context.register(customizerConfigurations);
            }
        });
    }

    /**
     * Same as above, with a single {@link ClientPolicyCustomizer} bean given directly (e.g. a lambda that captures
     * test-local holders).
     */
    private static void withClientPolicy(Map<String, String> properties, PolicyAssertions assertions,
                                         ClientPolicyCustomizer customizer) throws Exception {
        withClientPolicyInContext(properties, assertions,
                context -> context.registerBean(ClientPolicyCustomizer.class, () -> customizer));
    }

    private static void withClientPolicyInContext(Map<String, String> properties, PolicyAssertions assertions,
                                                  Consumer<AnnotationConfigApplicationContext> contextSetup) throws Exception {
        AerospikeProperties aerospikeProperties = new Binder(new MapConfigurationPropertySource(properties))
                .bind("spring.aerospike", AerospikeProperties.class)
                .orElseGet(AerospikeProperties::new);
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(AerospikeProperties.class, () -> aerospikeProperties);
            context.registerBean(AerospikeDataProperties.class, AerospikeDataProperties::new);
            contextSetup.accept(context);
            context.refresh();
            AerospikeReactiveDataConfiguration configuration = new AerospikeReactiveDataConfiguration();
            context.getAutowireCapableBeanFactory().autowireBean(configuration);
            configuration.setEnvironment(new MockEnvironment());
            ClientPolicy clientPolicy = configuration.getClientPolicy();
            try {
                assertions.accept(clientPolicy);
            } finally {
                if (clientPolicy.eventLoops != null) {
                    clientPolicy.eventLoops.close();
                }
            }
        }
    }

    @Test
    public void batchSendKeyPropertiesAreMapped() throws Exception {
        withClientPolicy(Map.of(
                PREFIX + "hosts", "localhost:3000",
                PREFIX + "batch-write.send-key", "true",
                PREFIX + "batch-delete.send-key", "true",
                PREFIX + "batch-udf.send-key", "true"), policy -> {
            assertThat(policy.batchWritePolicyDefault.sendKey).isTrue();
            assertThat(policy.batchDeletePolicyDefault.sendKey).isTrue();
            assertThat(policy.batchUDFPolicyDefault.sendKey).isTrue();
        });
    }

    @Test
    public void propertiesAreStillMapped() throws Exception {
        withClientPolicy(Map.of(
                PREFIX + "hosts", "localhost:3000",
                PREFIX + "cluster-name", "test-cluster",
                PREFIX + "write.durable-delete", "true",
                PREFIX + "batch-write.durable-delete", "true"), policy -> {
            assertThat(policy.clusterName).isEqualTo("test-cluster");
            assertThat(policy.writePolicyDefault.durableDelete).isTrue();
            assertThat(policy.batchWritePolicyDefault.durableDelete).isTrue();
        });
    }

    @Test
    public void customizerIsAppliedAfterPropertyMapping() throws Exception {
        AtomicReference<String> clusterNameSeenByCustomizer = new AtomicReference<>();
        ClientPolicyCustomizer customizer = policy -> {
            clusterNameSeenByCustomizer.set(policy.clusterName);
            policy.clusterName = "fromCustomizer";
            policy.batchWritePolicyDefault.sendKey = true;
        };
        withClientPolicy(Map.of(
                PREFIX + "hosts", "localhost:3000",
                PREFIX + "cluster-name", "fromProps"), policy -> {
            assertThat(clusterNameSeenByCustomizer.get()).isEqualTo("fromProps");
            assertThat(policy.clusterName).isEqualTo("fromCustomizer");
            // the properties mapping leaves batchWritePolicyDefault.sendKey unset; the customizer has the last word
            assertThat(policy.batchWritePolicyDefault.sendKey).isTrue();
        }, customizer);
    }

    @Test
    public void multipleCustomizersAppliedInOrder() throws Exception {
        withClientPolicy(Map.of(
                PREFIX + "hosts", "localhost:3000",
                PREFIX + "cluster-name", "base"), policy ->
                assertThat(policy.clusterName).isEqualTo("baseOABC"), OrderedCustomizersConfiguration.class);
    }

    @Test
    public void customizerReceivesPolicyWithEventLoops() throws Exception {
        AtomicBoolean hadEventLoops = new AtomicBoolean();
        ClientPolicyCustomizer customizer = policy -> hadEventLoops.set(policy.eventLoops != null);
        withClientPolicy(Map.of(PREFIX + "hosts", "localhost:3000"), policy -> {
            assertThat(hadEventLoops).isTrue();
            assertThat(policy.eventLoops).isNotNull();
        }, customizer);
    }

    @Test
    public void noCustomizerBeansIsFine() throws Exception {
        withClientPolicy(Map.of(
                PREFIX + "hosts", "localhost:3000",
                PREFIX + "cluster-name", "base"), policy ->
                assertThat(policy.clusterName).isEqualTo("base"));
    }

    @Test
    public void eventLoopsAreCreatedFromProperties() throws Exception {
        withClientPolicy(Map.of(
                PREFIX + "hosts", "localhost:3000",
                PREFIX + "event-loops.event-loops-type", "nio"), policy ->
                assertThat(policy.eventLoops).isInstanceOf(NioEventLoops.class));
    }

    @Configuration
    static class OrderedCustomizersConfiguration {

        @Bean
        @Order(30)
        ClientPolicyCustomizer third() {
            return policy -> policy.clusterName += "C";
        }

        @Bean
        @Order(10)
        ClientPolicyCustomizer first() {
            return policy -> policy.clusterName += "A";
        }

        @Bean
        @Order(20)
        ClientPolicyCustomizer second() {
            return policy -> policy.clusterName += "B";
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

    @FunctionalInterface
    private interface PolicyAssertions {

        void accept(ClientPolicy clientPolicy) throws Exception;
    }
}
