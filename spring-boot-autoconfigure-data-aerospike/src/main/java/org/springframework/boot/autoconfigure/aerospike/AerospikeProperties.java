/*
 * Copyright 2019 the original author or authors.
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

import com.aerospike.client.async.EventPolicy;
import com.aerospike.client.policy.AuthMode;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.springframework.boot.autoconfigure.util.EventLoopsFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.DeprecatedConfigurationProperty;

import java.time.Duration;

import static org.springframework.data.aerospike.config.AerospikeDataConfigurationSupport.CONFIG_PREFIX_CONNECTION;

/**
 * Basic configuration properties for Aerospike client.
 * For more details on each option see corresponding field documentation in {@link com.aerospike.client.policy.ClientPolicy}.
 *
 * @author Anastasiia Smirnova
 */
@Data
@ConfigurationProperties(prefix = CONFIG_PREFIX_CONNECTION)
public class AerospikeProperties {

    /**
     * Potential hosts to seed the cluster from string format: hostname1:port1,hostname2:port2 ... .
     * <p>
     * See {@link com.aerospike.client.Host#parseHosts} documentation for more details.
     *
     */
    private String hosts;

    /**
     * Port is used if no port specified in AerospikeProperties#hosts.
     * <p>
     * See {@link com.aerospike.client.Host#parseHosts} documentation for more details.
     *
     */
    private int defaultPort = 3000;

    /**
     * User authentication to cluster.
     */
    private String user;

    /**
     * Password authentication to cluster.
     */
    public String password;

    /**
     * Expected cluster name.
     */
    private String clusterName;

    /**
     * Authentication mode used when user/password is defined.
     */
    private AuthMode authMode;

    /**
     * Initial host connection timeout.
     */
    private Duration connectTimeout = Duration.ofSeconds(10);

    /**
     * Login timeout.
     */
    private Duration loginTimeout;

    /**
     * Minimum number of synchronous connections allowed per server node
     */
    private Integer minConnsPerNode;

    /**
     * Maximum number of connections allowed per server node.
     */
    private Integer maxConnsPerNode;

    /**
     * Number of synchronous connection pools used for each node.
     */
    private Integer connPoolsPerNode;

    /**
     * Maximum socket idle.
     */
    private Duration maxSocketIdle;

    /**
     * Interval between cluster tends by maintenance thread.
     */
    private Duration tendInterval;

    /**
     * Throw exception if all seed connections fail on cluster instantiation.
     */
    private Boolean failIfNotConnected = true;

    private InfoPolicyDefault info = new InfoPolicyDefault();

    private ReadPolicyDefault read = new ReadPolicyDefault();

    private WritePolicyDefault write = new WritePolicyDefault();

    private BatchPolicyDefault batch = new BatchPolicyDefault();

    private BatchWritePolicyDefault batchWrite = new BatchWritePolicyDefault();

    private BatchDeletePolicyDefault batchDelete = new BatchDeletePolicyDefault();

    private BatchUDFPolicyDefault batchUdf = new BatchUDFPolicyDefault();

    private QueryPolicyDefault query = new QueryPolicyDefault();

    private EventLoopsProperties eventLoops = new EventLoopsProperties();

    /**
     * For more details on each option see corresponding field documentation in {@link com.aerospike.client.policy.Policy}.
     */
    @Data
    public abstract static class PolicyDefault {

        /**
         * Socket idle timeout when processing a database command.
         */
        public Duration socketTimeout;

        /**
         * Total transaction timeout.
         */
        public Duration totalTimeout;

        /**
         * Delay after socket read timeout in an attempt to recover the socket
         * in the background.
         */
        public Duration timeoutDelay;

        /**
         * Maximum number of retries before aborting the current transaction.
         * NOTE: The initial attempt is not counted as a retry.
         */
        public Integer maxRetries;

        /**
         * Time to sleep between retries.
         */
        public Duration sleepBetweenRetries;

        /**
         * If the key is sent in a write operation, it will be stored with the record on the server.
         */
        public Boolean sendKey;
    }

    /**
     * For more details on each option see corresponding field documentation in {@link com.aerospike.client.policy.QueryPolicy}.
     */
    @Data
    public static class QueryPolicyDefault extends PolicyDefault {

        /**
         * Approximate number of records to return to client.
         */
        public Long maxRecords;

        /**
         * Maximum number of concurrent requests to server nodes at any point in time.
         */
        public Integer maxConcurrentNodes;

        /**
         * Number of records to place in queue before blocking.
         */
        public Integer recordQueueSize;

        /**
         * Should bin data be retrieved. If false, only record digests (and user keys
         * if stored on the server) are retrieved.
         */
        public Boolean includeBinData;

        /**
         * Terminate query if cluster is in migration state.
         */
        public Boolean failOnClusterChange;
    }

    @Data
    public static class ReadPolicyDefault extends PolicyDefault {
    }

    /**
     * For more details on each option see corresponding field documentation in {@link com.aerospike.client.policy.WritePolicy}.
     */
    @Data
    public static class WritePolicyDefault extends PolicyDefault {

        /**
         * If the transaction results in a record deletion, leave a tombstone for the record.
         */
        public Boolean durableDelete;
    }

    /**
     * For more details on each option see corresponding field documentation in {@link com.aerospike.client.policy.BatchPolicy}.
     */
    @Data
    public static class BatchPolicyDefault extends PolicyDefault {

        /**
         * Number of concurrent synchronous batch request threads to server nodes.
         */
        public Integer maxConcurrentThreads;

        /**
         * Allow batch to be processed immediately in the server's receiving thread.
         */
        public Boolean allowInline;

        /**
         * Send set name for every key in the batch.
         */
        public Boolean sendSetName;
    }

    /**
     * Options shared by the batch record policies ({@link com.aerospike.client.policy.BatchWritePolicy},
     * {@link com.aerospike.client.policy.BatchDeletePolicy}, {@link com.aerospike.client.policy.BatchUDFPolicy}).
     * These client policies do not extend {@link com.aerospike.client.policy.Policy}, so only {@code sendKey} and
     * {@code durableDelete} are applied. Timeouts and retries of a batch command are configured on the parent
     * batch policy ({@code spring.aerospike.batch.*}, used by Spring Data batch operations).
     */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @ToString(callSuper = true)
    public abstract static class BatchRecordPolicyDefault extends PolicyDefault {

        private static final String NOT_APPLIED_REASON = "Not supported by batch record policies, has no effect. " +
            "Timeouts and retries of a batch command are configured with spring.aerospike.batch.*";

        /**
         * If the transaction results in a record deletion, leave a tombstone for the record.
         */
        public Boolean durableDelete;

        /**
         * @deprecated not supported by batch record policies, has no effect.
         */
        @Override
        @Deprecated(since = "0.26.0")
        @DeprecatedConfigurationProperty(reason = NOT_APPLIED_REASON, since = "0.26.0")
        public Duration getSocketTimeout() {
            return super.getSocketTimeout();
        }

        /**
         * @deprecated not supported by batch record policies, has no effect.
         */
        @Override
        @Deprecated(since = "0.26.0")
        @DeprecatedConfigurationProperty(reason = NOT_APPLIED_REASON, since = "0.26.0")
        public Duration getTotalTimeout() {
            return super.getTotalTimeout();
        }

        /**
         * @deprecated not supported by batch record policies, has no effect.
         */
        @Override
        @Deprecated(since = "0.26.0")
        @DeprecatedConfigurationProperty(reason = NOT_APPLIED_REASON, since = "0.26.0")
        public Duration getTimeoutDelay() {
            return super.getTimeoutDelay();
        }

        /**
         * @deprecated not supported by batch record policies, has no effect.
         */
        @Override
        @Deprecated(since = "0.26.0")
        @DeprecatedConfigurationProperty(reason = NOT_APPLIED_REASON, since = "0.26.0")
        public Integer getMaxRetries() {
            return super.getMaxRetries();
        }

        /**
         * @deprecated not supported by batch record policies, has no effect.
         */
        @Override
        @Deprecated(since = "0.26.0")
        @DeprecatedConfigurationProperty(reason = NOT_APPLIED_REASON, since = "0.26.0")
        public Duration getSleepBetweenRetries() {
            return super.getSleepBetweenRetries();
        }
    }

    /**
     * For more details on each option see corresponding field documentation in {@link com.aerospike.client.policy.BatchWritePolicy}.
     */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @ToString(callSuper = true)
    public static class BatchWritePolicyDefault extends BatchRecordPolicyDefault {
    }

    /**
     * For more details on each option see corresponding field documentation in {@link com.aerospike.client.policy.BatchDeletePolicy}.
     */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @ToString(callSuper = true)
    public static class BatchDeletePolicyDefault extends BatchRecordPolicyDefault {
    }

    /**
     * For more details on each option see corresponding field documentation in {@link com.aerospike.client.policy.BatchUDFPolicy}.
     */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @ToString(callSuper = true)
    public static class BatchUDFPolicyDefault extends BatchRecordPolicyDefault {
    }

    /**
     * For more details on each option see corresponding field documentation in {@link com.aerospike.client.policy.InfoPolicy}.
     */
    @Data
    public static class InfoPolicyDefault {

        /**
         * Info command socket timeout.
         */
        public Duration timeout;
    }

    /**
     * Properties for EventLoops configuration used in reactive Aerospike clients.
     * Applied when using reactive modules
     * via {@link EventLoopsFactory}.
     * <p>
     * For details see {@link com.aerospike.client.async.EventPolicy}.
     * Note: When using NettyEventLoops, it is required to have Netty on the classpath
     */
    @Data
    public static class EventLoopsProperties {

        /**
         * EventLoops type: {@code netty} (stands for NettyEventLoops) or {@code nio} (stands for NioEventLoops). For details see
         * {@link com.aerospike.client.async.NioEventLoops}, {@link com.aerospike.client.async.NettyEventLoops}.
         * Default value is {@code nio}.
         */
        public String eventLoopsType = "nio";
        /**
         * Maximal amount of async commands to be processed in each event loop. Default value is 0.
         */
        public int maxCommandsInProcess = 0;
        /**
         * Maximal amount of async commands to be stored in each event loop's delay queue. Default value is 0.
         */
        public int maxCommandsInQueue = 0;
        /**
         * Initial capacity of each event loop's delay queue. Default value is 256.
         */
        public int queueInitialCapacity = 256;
        /**
         * Minimum command timeout in milliseconds that will be specified for this event loop group.
         * Default value is 100.
         */
        public int minTimeout = 100;
        /**
         * The number of ticks per wheel for HashedWheelTimer in each event loop. Default value is 256.
         */
        public int ticksPerWheel = 256;
        /**
         * Expected number of concurrent asynchronous commands in each event loop that are active at any point in time.
         * Default value is 256.
         */
        public int commandsPerEventLoop = 256;
        /**
         * Number of threads to be used. Default value is 0.
         */
        public int threads = 0;
        /**
         * EventLoops group type: NioEventLoopGroup, EpollEventLoopGroup, KQueueEventLoopGroup.
         * Default value is NioEventLoopGroup.
         */
        public String groupType = "NioEventLoopGroup";
        /**
         * Only if NioEventLoops are used. Daemon parameter for NioEventLoops constructor. For details see
         * {@link com.aerospike.client.async.NioEventLoops#NioEventLoops(EventPolicy, int, boolean, String)}.
         * Default value is {@code false}.
         */
        public boolean nioDaemonThreads = false;
        /**
         * Only if NioEventLoops are used. Event loop thread pool name for NioEventLoops constructor. For details see
         * {@link com.aerospike.client.async.NioEventLoops#NioEventLoops(EventPolicy, int, boolean, String)}.
         * Default value is "aerospike-nio-event-loop".
         */
        public String nioPoolName = "aerospike-nio-event-loop";
    }
}
