package com.land.cue;

import jakarta.annotation.Resource;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.admin.TopicDescription;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaAdmin;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 手动创建和查看订单 Topic。
 */
@Disabled("手动创建 Topic 时移除此注解，用完后恢复")
@SpringBootTest
public class KafkaTopicTest {

    @Resource
    private KafkaAdmin kafkaAdmin;

    /**
     * 创建订单 Topic。
     * 已经存在时不会修改原有配置。
     */
    @Test
    void createOrderTopic() throws Exception {
        NewTopic topic = new NewTopic(
                "cue-ticket-order", // Topic 名称
                3,                  // 分区数量
                (short) 3           // 每个分区的副本数量
        ).configs(Map.of(
                "min.insync.replicas", "2" // 最小同步副本数
        ));

        // KafkaAdmin 使用 application-kafka.yml 中配置的集群地址
        kafkaAdmin.createOrModifyTopics(topic);

        System.out.println("Topic 创建请求已执行");
    }

    /**
     * 查看 Topic 的分区、副本和 ISR。
     */
    @Test
    void describeOrderTopic() throws Exception {
        try (AdminClient admin = AdminClient.create(
                kafkaAdmin.getConfigurationProperties())) {

            Map<String, TopicDescription> descriptions = admin
                    .describeTopics(List.of("cue-ticket-order"))
                    .allTopicNames()
                    .get(10, TimeUnit.SECONDS);

            TopicDescription description = descriptions.get("cue-ticket-order");

            description.partitions().forEach(partition ->
                    System.out.println(
                            "分区：" + partition.partition()
                                    + "，Leader：" + partition.leader().id()
                                    + "，副本：" + partition.replicas()
                                    + "，ISR：" + partition.isr()
                    )
            );
        }
    }
}