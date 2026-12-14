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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests of the {@link ClientPolicy} bean created by {@link AerospikeAutoConfiguration}. No Aerospike cluster is
 * required: the client itself is not created.
 */
@ExtendWith(OutputCaptureExtension.class)
public class AerospikeAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AerospikeAutoConfiguration.class))
            .withPropertyValues("spring.aerospike.hosts=localhost:3000");

    @Test
    public void clientPolicyBeanMapsBatchSendKeyForAllBatchPolicies() {
        contextRunner
                .withPropertyValues(
                        "spring.aerospike.batch-write.send-key=true",
                        "spring.aerospike.batch-delete.send-key=true",
                        "spring.aerospike.batch-udf.send-key=true")
                .run(context -> {
                    ClientPolicy policy = context.getBean(ClientPolicy.class);
                    try {
                        assertThat(policy.batchWritePolicyDefault.sendKey).isTrue();
                        assertThat(policy.batchDeletePolicyDefault.sendKey).isTrue();
                        assertThat(policy.batchUDFPolicyDefault.sendKey).isTrue();
                    } finally {
                        closeEventLoops(policy);
                    }
                });
    }

    @Test
    public void deprecatedBatchPropertiesAreBoundButNotAppliedAndLogged(CapturedOutput output) {
        contextRunner
                .withPropertyValues("spring.aerospike.batch-write.total-timeout=5s",
                        "spring.aerospike.batch-write.max-retries=7")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    AerospikeProperties properties = context.getBean(AerospikeProperties.class);
                    assertThat(properties.getBatchWrite().totalTimeout).isEqualTo(Duration.ofSeconds(5));
                    assertThat(properties.getBatchWrite().maxRetries).isEqualTo(7);
                    ClientPolicy policy = context.getBean(ClientPolicy.class);
                    try {
                        assertThat(policy.batchPolicyDefault.totalTimeout).isNotEqualTo(5000);
                        assertThat(policy.batchPolicyDefault.maxRetries).isNotEqualTo(7);
                        assertThat(output).contains("'spring.aerospike.batch-write.socket-timeout'")
                                .contains("are deprecated and have no effect")
                                .doesNotContain("'spring.aerospike.batch-delete.socket-timeout'");
                    } finally {
                        closeEventLoops(policy);
                    }
                });
    }

    @Test
    public void customizerIsAppliedAfterPropertyMapping() {
        contextRunner
                .withUserConfiguration(OverridingCustomizerConfiguration.class)
                .withPropertyValues("spring.aerospike.cluster-name=fromProps",
                        "spring.aerospike.max-conns-per-node=50")
                .run(context -> {
                    ClientPolicy policy = context.getBean(ClientPolicy.class);
                    try {
                        assertThat(policy.clusterName).isEqualTo("fromCustomizer");
                        assertThat(policy.maxConnsPerNode).isEqualTo(77);
                    } finally {
                        closeEventLoops(policy);
                    }
                });
    }

    @Test
    public void multipleCustomizersAppliedInOrder() {
        contextRunner
                .withUserConfiguration(OrderedCustomizersConfiguration.class)
                .withPropertyValues("spring.aerospike.cluster-name=base")
                .run(context -> {
                    ClientPolicy policy = context.getBean(ClientPolicy.class);
                    try {
                        assertThat(policy.clusterName).isEqualTo("baseABC");
                    } finally {
                        closeEventLoops(policy);
                    }
                });
    }

    @Test
    public void userDefinedClientPolicyBackOff() {
        contextRunner
                .withUserConfiguration(UserClientPolicyConfiguration.class)
                .withPropertyValues("spring.aerospike.cluster-name=fromProps")
                .run(context -> {
                    ClientPolicy policy = context.getBean(ClientPolicy.class);
                    try {
                        assertThat(context).hasSingleBean(ClientPolicy.class);
                        assertThat(policy.clusterName).isEqualTo("userDefined");
                    } finally {
                        closeEventLoops(policy);
                    }
                });
    }

    @Configuration
    static class OverridingCustomizerConfiguration {

        @Bean
        ClientPolicyCustomizer overridingCustomizer() {
            return policy -> {
                policy.clusterName = "fromCustomizer";
                policy.maxConnsPerNode = 77;
            };
        }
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
    }

    @Configuration
    static class UserClientPolicyConfiguration {

        @Bean
        ClientPolicy userClientPolicy() {
            ClientPolicy policy = new ClientPolicy();
            policy.clusterName = "userDefined";
            return policy;
        }

        // Not applied: the user-defined ClientPolicy replaces the auto-configured one
        @Bean
        ClientPolicyCustomizer ignoredCustomizer() {
            return policy -> policy.clusterName = "customized";
        }
    }

    private static void closeEventLoops(ClientPolicy policy) {
        if (policy.eventLoops != null) {
            policy.eventLoops.close();
        }
    }
}
