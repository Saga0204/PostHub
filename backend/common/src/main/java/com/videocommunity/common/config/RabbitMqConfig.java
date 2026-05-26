package com.videocommunity.common.config;

import com.videocommunity.common.constant.MqConstants;
import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    // ========== Exchanges ==========
    @Bean
    public TopicExchange interactExchange() {
        return new TopicExchange(MqConstants.EXCHANGE_INTERACT, true, false);
    }

    @Bean
    public TopicExchange barrageExchange() {
        return new TopicExchange(MqConstants.EXCHANGE_BARRAGE, true, false);
    }

    @Bean
    public TopicExchange videoExchange() {
        return new TopicExchange(MqConstants.EXCHANGE_VIDEO, true, false);
    }

    // ========== Queues ==========
    @Bean
    public Queue likeQueue() {
        return QueueBuilder.durable(MqConstants.QUEUE_LIKE)
                .deadLetterExchange("video.dlx.exchange")
                .deadLetterRoutingKey("video.dlx.routing")
                .build();
    }

    @Bean
    public Queue coinQueue() {
        return QueueBuilder.durable(MqConstants.QUEUE_COIN)
                .deadLetterExchange("video.dlx.exchange")
                .deadLetterRoutingKey("video.dlx.routing")
                .build();
    }

    @Bean
    public Queue favoriteQueue() {
        return QueueBuilder.durable(MqConstants.QUEUE_FAVORITE)
                .deadLetterExchange("video.dlx.exchange")
                .deadLetterRoutingKey("video.dlx.routing")
                .build();
    }

    @Bean
    public Queue followQueue() {
        return QueueBuilder.durable(MqConstants.QUEUE_FOLLOW)
                .deadLetterExchange("video.dlx.exchange")
                .deadLetterRoutingKey("video.dlx.routing")
                .build();
    }

    @Bean
    public Queue commentQueue() {
        return QueueBuilder.durable(MqConstants.QUEUE_COMMENT)
                .deadLetterExchange("video.dlx.exchange")
                .deadLetterRoutingKey("video.dlx.routing")
                .build();
    }

    @Bean
    public Queue playCountQueue() {
        return QueueBuilder.durable(MqConstants.QUEUE_PLAY_COUNT)
                .deadLetterExchange("video.dlx.exchange")
                .deadLetterRoutingKey("video.dlx.routing")
                .build();
    }

    @Bean
    public Queue barrageQueue() {
        return QueueBuilder.durable(MqConstants.QUEUE_BARRAGE)
                .deadLetterExchange("video.dlx.exchange")
                .deadLetterRoutingKey("video.dlx.routing")
                .build();
    }

    @Bean
    public Queue bookmarkQueue() {
        return QueueBuilder.durable(MqConstants.QUEUE_BOOKMARK)
                .deadLetterExchange("video.dlx.exchange")
                .deadLetterRoutingKey("video.dlx.routing")
                .build();
    }

    @Bean
    public Queue readHistoryQueue() {
        return QueueBuilder.durable(MqConstants.QUEUE_READ_HISTORY)
                .deadLetterExchange("video.dlx.exchange")
                .deadLetterRoutingKey("video.dlx.routing")
                .build();
    }

    // ========== Dynamic Path Auth ==========
    @Bean
    public Queue pathCollectGatewayQueue() {
        return new Queue("controller.path.collect", true);
    }

    // ========== Dead Letter ==========
    @Bean
    public TopicExchange dlxExchange() {
        return new TopicExchange("video.dlx.exchange", true, false);
    }

    @Bean
    public Queue dlxQueue() {
        return new Queue("video.dlx.queue", true);
    }

    @Bean
    public Binding dlxBinding() {
        return BindingBuilder.bind(dlxQueue()).to(dlxExchange()).with("video.dlx.routing");
    }

    // ========== Bindings ==========
    @Bean
    public Binding likeBinding() {
        return BindingBuilder.bind(likeQueue()).to(interactExchange()).with(MqConstants.ROUTING_LIKE);
    }

    @Bean
    public Binding coinBinding() {
        return BindingBuilder.bind(coinQueue()).to(interactExchange()).with(MqConstants.ROUTING_COIN);
    }

    @Bean
    public Binding favoriteBinding() {
        return BindingBuilder.bind(favoriteQueue()).to(interactExchange()).with(MqConstants.ROUTING_FAVORITE);
    }

    @Bean
    public Binding followBinding() {
        return BindingBuilder.bind(followQueue()).to(interactExchange()).with(MqConstants.ROUTING_FOLLOW);
    }

    @Bean
    public Binding commentBinding() {
        return BindingBuilder.bind(commentQueue()).to(interactExchange()).with(MqConstants.ROUTING_COMMENT);
    }

    @Bean
    public Binding playCountBinding() {
        return BindingBuilder.bind(playCountQueue()).to(videoExchange()).with(MqConstants.ROUTING_PLAY_COUNT);
    }

    @Bean
    public Binding bookmarkBinding() {
        return BindingBuilder.bind(bookmarkQueue()).to(videoExchange()).with(MqConstants.ROUTING_BOOKMARK);
    }

    @Bean
    public Binding readHistoryBinding() {
        return BindingBuilder.bind(readHistoryQueue()).to(videoExchange()).with(MqConstants.ROUTING_READ_HISTORY);
    }

    @Bean
    public Binding barrageBinding() {
        return BindingBuilder.bind(barrageQueue()).to(barrageExchange()).with(MqConstants.ROUTING_BARRAGE);
    }

    // ========== Path Collect ==========
    @Bean
    public TopicExchange pathExchange() {
        return new TopicExchange(MqConstants.EXCHANGE_PATH, true, false);
    }

    @Bean
    public Queue pathCollectQueue() {
        return new Queue(MqConstants.QUEUE_PATH_COLLECT, true);
    }

    @Bean
    public Queue pathStorageQueue() {
        return new Queue(MqConstants.QUEUE_PATH_STORAGE, true);
    }

    @Bean
    public Binding pathCollectBinding() {
        return BindingBuilder.bind(pathCollectQueue()).to(pathExchange()).with(MqConstants.ROUTING_PATH);
    }

    @Bean
    public Binding pathStorageBinding() {
        return BindingBuilder.bind(pathStorageQueue()).to(pathExchange()).with(MqConstants.ROUTING_PATH);
    }
}
