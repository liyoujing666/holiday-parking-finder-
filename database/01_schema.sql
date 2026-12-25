-- ============================================================
-- 姑苏有位 · 苏州节假日智慧查询停车位系统
-- MySQL 8.0+ 建表脚本（可重复执行，会重建全部业务表）
-- ============================================================
CREATE DATABASE IF NOT EXISTS holiday_parking
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE holiday_parking;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS parking_report;
DROP TABLE IF EXISTS favorite;
DROP TABLE IF EXISTS occupancy_pattern;
DROP TABLE IF EXISTS holiday_calendar;
DROP TABLE IF EXISTS parking_lot;
DROP TABLE IF EXISTS destination;
DROP TABLE IF EXISTS sys_user;

CREATE TABLE sys_user (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户主键',
  username      VARCHAR(32)  NOT NULL COMMENT '登录用户名',
  password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码哈希',
  nickname      VARCHAR(40)  NOT NULL COMMENT '昵称',
  phone         VARCHAR(20)  DEFAULT NULL COMMENT '手机号（选填）',
  role          VARCHAR(16)  NOT NULL DEFAULT 'USER' COMMENT 'USER / ADMIN',
  status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1 正常，0 停用',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_username (username),
  CONSTRAINT chk_user_role CHECK (role IN ('USER', 'ADMIN')),
  CONSTRAINT chk_user_status CHECK (status IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统用户';

CREATE TABLE destination (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '目的地主键',
  name        VARCHAR(80)  NOT NULL COMMENT '目的地名称',
  district    VARCHAR(32)  NOT NULL COMMENT '所在区县',
  address     VARCHAR(160) NOT NULL COMMENT '地址描述',
  longitude   DECIMAL(10, 6) NOT NULL COMMENT '经度（GCJ-02，演示坐标）',
  latitude    DECIMAL(10, 6) NOT NULL COMMENT '纬度（GCJ-02，演示坐标）',
  category    VARCHAR(32)  NOT NULL COMMENT '园林 / 文博 / 街区 / 古镇 / 商圈 / 湖滨 / 交通等',
  aliases     VARCHAR(240) NOT NULL DEFAULT '' COMMENT '检索别名，使用 | 分隔',
  description VARCHAR(300) NOT NULL DEFAULT '' COMMENT '出行提示',
  sort_order  INT          NOT NULL DEFAULT 0 COMMENT '默认排序值',
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_destination_name (name),
  KEY idx_destination_district (district)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '热门出行目的地';

CREATE TABLE parking_lot (
  id             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '停车场主键',
  code           VARCHAR(30)   NOT NULL COMMENT '停车场编号',
  name           VARCHAR(80)   NOT NULL COMMENT '停车场名称',
  district       VARCHAR(32)   NOT NULL COMMENT '所在区县',
  address        VARCHAR(160)  NOT NULL COMMENT '地址描述',
  longitude      DECIMAL(10, 6) NOT NULL COMMENT '经度（GCJ-02，演示坐标）',
  latitude       DECIMAL(10, 6) NOT NULL COMMENT '纬度（GCJ-02，演示坐标）',
  total_spaces   INT           NOT NULL COMMENT '总泊位数',
  free_spaces    INT           NOT NULL COMMENT '当前登记余位',
  price_per_hour DECIMAL(6, 2) NOT NULL COMMENT '小型车每小时价格（元）',
  daily_cap      DECIMAL(6, 2) NOT NULL DEFAULT 0 COMMENT '日封顶价（元），0 表示不封顶',
  open_hours     VARCHAR(32)   NOT NULL DEFAULT '00:00-24:00' COMMENT '开放时间，例如 07:00-22:00',
  has_charging   TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否有充电车位',
  has_accessible TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否有无障碍车位',
  has_guard      TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否有现场管理员',
  operator       VARCHAR(80)   NOT NULL DEFAULT '' COMMENT '运营管理方',
  data_source    VARCHAR(120)  NOT NULL DEFAULT '' COMMENT '数据来源说明',
  notice         VARCHAR(240)  NOT NULL DEFAULT '' COMMENT '服务提示',
  status         VARCHAR(16)   NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN / MAINTENANCE / CLOSED',
  created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_lot_code (code),
  KEY idx_lot_district (district),
  KEY idx_lot_status (status),
  CONSTRAINT chk_lot_spaces CHECK (total_spaces >= 1 AND free_spaces >= 0 AND free_spaces <= total_spaces),
  CONSTRAINT chk_lot_price CHECK (price_per_hour >= 0 AND daily_cap >= 0),
  CONSTRAINT chk_lot_status CHECK (status IN ('OPEN', 'MAINTENANCE', 'CLOSED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '停车场资源（初始化演示数据）';

CREATE TABLE holiday_calendar (
  id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '日历主键',
  calendar_date DATE       NOT NULL COMMENT '日期',
  holiday_name VARCHAR(50) NOT NULL DEFAULT '' COMMENT '节假日名称或调休说明',
  day_type     VARCHAR(24) NOT NULL COMMENT 'HOLIDAY / WEEKEND / WORKDAY / ADJUSTED_WORKDAY',
  description  VARCHAR(240) NOT NULL DEFAULT '' COMMENT '放假调休说明',
  created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_calendar_date (calendar_date),
  KEY idx_calendar_type (day_type),
  CONSTRAINT chk_calendar_type CHECK (day_type IN ('HOLIDAY', 'WEEKEND', 'WORKDAY', 'ADJUSTED_WORKDAY'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '节假日与调休日历（显式登记日）';

CREATE TABLE occupancy_pattern (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '样本主键',
  lot_id         BIGINT       NOT NULL COMMENT '停车场主键',
  day_type       TINYINT      NOT NULL COMMENT '1 节假日 / 2 周末 / 3 工作日',
  hour_slot      TINYINT      NOT NULL COMMENT '小时 0-23',
  occupancy_rate DECIMAL(5, 4) NOT NULL COMMENT '历史平均占用率 0-1',
  sample_days    SMALLINT     NOT NULL DEFAULT 0 COMMENT '建模参考样本天数（演示口径）',
  updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_pattern (lot_id, day_type, hour_slot),
  CONSTRAINT fk_pattern_lot FOREIGN KEY (lot_id) REFERENCES parking_lot (id) ON DELETE CASCADE,
  CONSTRAINT chk_pattern_day_type CHECK (day_type IN (1, 2, 3)),
  CONSTRAINT chk_pattern_hour CHECK (hour_slot BETWEEN 0 AND 23),
  CONSTRAINT chk_pattern_rate CHECK (occupancy_rate >= 0 AND occupancy_rate <= 1),
  CONSTRAINT chk_pattern_sample CHECK (sample_days >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '分时占用率模式样本（初始化曲线，非真实采集）';

CREATE TABLE favorite (
  id         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '收藏主键',
  user_id    BIGINT   NOT NULL COMMENT '用户主键',
  lot_id     BIGINT   NOT NULL COMMENT '停车场主键',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_favorite_user_lot (user_id, lot_id),
  KEY idx_favorite_user (user_id),
  CONSTRAINT fk_favorite_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE,
  CONSTRAINT fk_favorite_lot FOREIGN KEY (lot_id) REFERENCES parking_lot (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户收藏停车场';

CREATE TABLE parking_report (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '上报主键',
  user_id       BIGINT       NOT NULL COMMENT '上报用户主键',
  lot_id        BIGINT       NOT NULL COMMENT '停车场主键',
  reported_free INT          NOT NULL COMMENT '车主现场看到的余位',
  remark        VARCHAR(200) NOT NULL DEFAULT '' COMMENT '现场补充说明',
  status        VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED',
  reviewed_by   BIGINT       DEFAULT NULL COMMENT '审核管理员主键',
  reviewed_at   DATETIME     DEFAULT NULL COMMENT '审核时间',
  review_note   VARCHAR(200) NOT NULL DEFAULT '' COMMENT '审核说明',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_report_lot_status (lot_id, status),
  KEY idx_report_user (user_id),
  KEY idx_report_status_created (status, created_at),
  CONSTRAINT fk_report_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE,
  CONSTRAINT fk_report_lot FOREIGN KEY (lot_id) REFERENCES parking_lot (id) ON DELETE CASCADE,
  CONSTRAINT fk_report_reviewer FOREIGN KEY (reviewed_by) REFERENCES sys_user (id) ON DELETE SET NULL,
  CONSTRAINT chk_report_free CHECK (reported_free >= 0),
  CONSTRAINT chk_report_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '车主余位上报与审核记录';

SET FOREIGN_KEY_CHECKS = 1;
