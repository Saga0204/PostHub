package com.videocommunity.common.constant;

public class MqConstants {

    private MqConstants() {}

    public static final String EXCHANGE_INTERACT = "video.interact.exchange";
    public static final String EXCHANGE_BARRAGE = "video.barrage.exchange";
    public static final String EXCHANGE_VIDEO = "video.video.exchange";

    public static final String QUEUE_LIKE = "video.interact.like.queue";
    public static final String QUEUE_COIN = "video.interact.coin.queue";
    public static final String QUEUE_FAVORITE = "video.interact.favorite.queue";
    public static final String QUEUE_COMMENT = "video.interact.comment.queue";
    public static final String QUEUE_FOLLOW = "video.interact.follow.queue";
    public static final String QUEUE_PLAY_COUNT = "video.play.count.queue";
    public static final String QUEUE_BARRAGE = "video.barrage.queue";

    public static final String ROUTING_LIKE = "interact.like";
    public static final String ROUTING_COIN = "interact.coin";
    public static final String ROUTING_FAVORITE = "interact.favorite";
    public static final String ROUTING_COMMENT = "interact.comment";
    public static final String ROUTING_FOLLOW = "interact.follow";
    public static final String ROUTING_PLAY_COUNT = "video.play.count";
    public static final String ROUTING_BARRAGE = "barrage.send";

    public static final String EXCHANGE_PATH = "video.path.exchange";
    public static final String QUEUE_PATH_COLLECT = "video.path.collect.queue";
    public static final String QUEUE_PATH_STORAGE = "video.path.storage.queue";
    public static final String ROUTING_PATH = "path.collect";

    // Content-service async persistence queues
    public static final String QUEUE_BOOKMARK = "video.content.bookmark.queue";
    public static final String QUEUE_READ_HISTORY = "video.content.readhistory.queue";
    public static final String ROUTING_BOOKMARK = "content.bookmark";
    public static final String ROUTING_READ_HISTORY = "content.readhistory";
}
