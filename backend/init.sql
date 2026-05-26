-- 视频社区平台数据库初始化脚本
-- 数据库: video_community

CREATE DATABASE IF NOT EXISTS video_community DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE video_community;

-- 用户表
CREATE TABLE IF NOT EXISTS t_user (
    id BIGINT NOT NULL COMMENT '雪花ID',
    username VARCHAR(64) NOT NULL COMMENT '用户名',
    password VARCHAR(256) NOT NULL COMMENT '密码(BCrypt加密)',
    nickname VARCHAR(128) DEFAULT NULL COMMENT '昵称',
    avatar VARCHAR(512) DEFAULT NULL COMMENT '头像URL',
    email VARCHAR(128) DEFAULT NULL COMMENT '邮箱',
    phone VARCHAR(20) DEFAULT NULL COMMENT '手机号',
    gender TINYINT DEFAULT 0 COMMENT '性别 0未知 1男 2女',
    signature VARCHAR(256) DEFAULT NULL COMMENT '个性签名',
    status TINYINT DEFAULT 1 COMMENT '状态 1正常 0禁用',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除 0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 关注表
CREATE TABLE IF NOT EXISTS t_follow (
    id BIGINT NOT NULL COMMENT '雪花ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    follow_user_id BIGINT NOT NULL COMMENT '被关注用户ID',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_follow (user_id, follow_user_id),
    KEY idx_user_id (user_id),
    KEY idx_follow_user_id (follow_user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='关注表';

-- 视频表
CREATE TABLE IF NOT EXISTS t_video (
    id BIGINT NOT NULL COMMENT '雪花ID',
    user_id BIGINT NOT NULL COMMENT '作者用户ID',
    title VARCHAR(256) NOT NULL COMMENT '视频标题',
    description TEXT COMMENT '视频描述',
    video_url VARCHAR(512) DEFAULT NULL COMMENT '视频文件路径',
    cover_url VARCHAR(512) DEFAULT NULL COMMENT '封面图路径',
    tags VARCHAR(256) DEFAULT NULL COMMENT '标签(逗号分隔)',
    duration BIGINT DEFAULT 0 COMMENT '视频时长(秒)',
    play_count BIGINT DEFAULT 0 COMMENT '播放量',
    like_count BIGINT DEFAULT 0 COMMENT '点赞数',
    coin_count BIGINT DEFAULT 0 COMMENT '投币数',
    favorite_count BIGINT DEFAULT 0 COMMENT '收藏数',
    comment_count BIGINT DEFAULT 0 COMMENT '评论数',
    barrage_count BIGINT DEFAULT 0 COMMENT '弹幕数',
    status TINYINT DEFAULT 1 COMMENT '状态 1正常 0下架',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_user_id (user_id),
    KEY idx_play_count (play_count),
    KEY idx_create_time (create_time),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='视频表';

-- 点赞表
CREATE TABLE IF NOT EXISTS t_like (
    id BIGINT NOT NULL COMMENT '雪花ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    video_id BIGINT NOT NULL COMMENT '视频ID',
    status TINYINT DEFAULT 1 COMMENT '1点赞 0取消',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_video (user_id, video_id),
    KEY idx_video_id (video_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='点赞记录表';

-- 投币表
CREATE TABLE IF NOT EXISTS t_coin (
    id BIGINT NOT NULL COMMENT '雪花ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    video_id BIGINT NOT NULL COMMENT '视频ID',
    amount INT DEFAULT 1 COMMENT '投币数量 1或2',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_video (user_id, video_id),
    KEY idx_video_id (video_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='投币记录表';

-- 收藏表
CREATE TABLE IF NOT EXISTS t_favorite (
    id BIGINT NOT NULL COMMENT '雪花ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    video_id BIGINT NOT NULL COMMENT '视频ID',
    status TINYINT DEFAULT 1 COMMENT '1收藏 0取消',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_video (user_id, video_id),
    KEY idx_video_id (video_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收藏记录表';

-- 评论表
CREATE TABLE IF NOT EXISTS t_comment (
    id BIGINT NOT NULL COMMENT '雪花ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    video_id BIGINT NOT NULL COMMENT '视频ID',
    parent_id BIGINT DEFAULT 0 COMMENT '父评论ID 0为顶级评论',
    reply_user_id BIGINT DEFAULT 0 COMMENT '回复的用户ID',
    content TEXT NOT NULL COMMENT '评论内容',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_video_id (video_id),
    KEY idx_user_id (user_id),
    KEY idx_parent_id (parent_id),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评论表';

-- 通知表
CREATE TABLE IF NOT EXISTS t_notification (
    id BIGINT NOT NULL COMMENT '雪花ID',
    user_id BIGINT NOT NULL COMMENT '接收通知的用户ID',
    sender_id BIGINT NOT NULL COMMENT '触发操作的用户ID',
    sender_name VARCHAR(64) DEFAULT NULL COMMENT '触发者用户名',
    type TINYINT NOT NULL COMMENT '1点赞 2投币 3收藏 4评论',
    video_id BIGINT DEFAULT NULL COMMENT '关联视频ID',
    comment_id BIGINT DEFAULT NULL COMMENT '关联评论ID(评论回复时)',
    content VARCHAR(512) DEFAULT NULL COMMENT '通知内容',
    is_read TINYINT DEFAULT 0 COMMENT '0未读 1已读',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_user_read (user_id, is_read),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='通知表';

-- 弹幕表
CREATE TABLE IF NOT EXISTS t_barrage (
    id BIGINT NOT NULL COMMENT '雪花ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    username VARCHAR(64) DEFAULT NULL COMMENT '用户名',
    video_id BIGINT NOT NULL COMMENT '视频ID',
    content VARCHAR(256) NOT NULL COMMENT '弹幕内容',
    color VARCHAR(20) DEFAULT '#FFFFFF' COMMENT '弹幕颜色',
    position TINYINT DEFAULT 1 COMMENT '弹幕位置',
    video_time BIGINT DEFAULT 0 COMMENT '视频时间点(毫秒)',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_video_id (video_id),
    KEY idx_video_time (video_id, video_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='弹幕表';

-- 视频分类表
CREATE TABLE IF NOT EXISTS t_video_category (
    id INT NOT NULL AUTO_INCREMENT COMMENT '分类ID',
    name VARCHAR(64) NOT NULL COMMENT '分类名称',
    sort_order INT DEFAULT 0 COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='视频分类表';

-- 播放历史表
CREATE TABLE IF NOT EXISTS t_play_history (
    id BIGINT NOT NULL COMMENT '雪花ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    video_id BIGINT NOT NULL COMMENT '视频ID',
    play_position BIGINT DEFAULT 0 COMMENT '播放位置(秒)',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_video (user_id, video_id),
    KEY idx_user_id (user_id),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='播放历史表';

-- 稍后再看表
CREATE TABLE IF NOT EXISTS t_watch_later (
    id BIGINT NOT NULL COMMENT '雪花ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    video_id BIGINT NOT NULL COMMENT '视频ID',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_video (user_id, video_id),
    KEY idx_user_id (user_id),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='稍后再看表';

-- 搜索历史表
CREATE TABLE IF NOT EXISTS t_search_history (
    id BIGINT NOT NULL COMMENT '雪花ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    keyword VARCHAR(256) NOT NULL COMMENT '搜索关键词',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='搜索历史表';

-- 帖子表
CREATE TABLE IF NOT EXISTS t_post (
    id BIGINT NOT NULL COMMENT '雪花ID',
    user_id BIGINT NOT NULL COMMENT '作者用户ID',
    title VARCHAR(256) NOT NULL COMMENT '帖子标题',
    description TEXT COMMENT '帖子描述',
    category_id INT DEFAULT 0 COMMENT '分类ID',
    content TEXT COMMENT '帖子正文内容',
    images VARCHAR(2048) DEFAULT '[]' COMMENT '图片URL列表(JSON数组)',
    tags VARCHAR(256) DEFAULT NULL COMMENT '标签(逗号分隔)',
    view_count BIGINT DEFAULT 0 COMMENT '浏览量',
    like_count BIGINT DEFAULT 0 COMMENT '点赞数',
    coin_count BIGINT DEFAULT 0 COMMENT '投币数',
    favorite_count BIGINT DEFAULT 0 COMMENT '收藏数',
    comment_count BIGINT DEFAULT 0 COMMENT '评论数',
    status TINYINT DEFAULT 1 COMMENT '状态 1正常 0下架',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_user_id (user_id),
    KEY idx_view_count (view_count),
    KEY idx_create_time (create_time),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='帖子表';

-- 帖子分类表
CREATE TABLE IF NOT EXISTS t_post_category (
    id INT NOT NULL AUTO_INCREMENT COMMENT '分类ID',
    name VARCHAR(64) NOT NULL COMMENT '分类名称',
    sort_order INT DEFAULT 0 COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='帖子分类表';

-- 收藏(书签)表
CREATE TABLE IF NOT EXISTS t_bookmark (
    id BIGINT NOT NULL COMMENT '雪花ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    post_id BIGINT NOT NULL COMMENT '帖子ID',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_post (user_id, post_id),
    KEY idx_user_id (user_id),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收藏(书签)表';

-- 阅读历史表
CREATE TABLE IF NOT EXISTS t_read_history (
    id BIGINT NOT NULL COMMENT '雪花ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    post_id BIGINT NOT NULL COMMENT '帖子ID',
    read_position BIGINT DEFAULT 0 COMMENT '阅读位置',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_post (user_id, post_id),
    KEY idx_user_id (user_id),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='阅读历史表';
