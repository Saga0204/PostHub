package com.videocommunity.common.constant;

public class RedisConstants {

    private RedisConstants() {}

    public static final String KEY_VIDEO_DETAIL = "video:detail:";
    public static final String KEY_VIDEO_PLAY_COUNT = "video:playCount:";
    public static final String KEY_VIDEO_LIKE_COUNT = "video:likeCount:";
    public static final String KEY_VIDEO_COIN_COUNT = "video:coinCount:";
    public static final String KEY_VIDEO_FAVORITE_COUNT = "video:favoriteCount:";
    public static final String KEY_VIDEO_COMMENT_COUNT = "video:commentCount:";
    public static final String KEY_USER_LIKE = "user:like:";
    public static final String KEY_USER_COIN = "user:coin:";
    public static final String KEY_USER_FAVORITE = "user:favorite:";
    public static final long CACHE_EXPIRE_VIDEO_DETAIL = 30;
}
