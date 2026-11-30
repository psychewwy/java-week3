-- ============================================================
-- 第三周练习库初始化
-- 执行方式：Navicat 里 Ctrl+Shift+R 全跑，或在命令行 mysql -u root -p < 01_init.sql
-- ============================================================

DROP DATABASE IF EXISTS demo_week3;
CREATE DATABASE demo_week3 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE demo_week3;

-- ------------------------------------------------------------
-- 医生表：本周所有练习（Stream 处理、JDBC 增删改查、索引实验）都用它
-- ------------------------------------------------------------
/*
 * 【字段设计说明】
 *   id              BIGINT UNSIGNED：自增主键用 BIGINT 不用 INT，INT 上限 21 亿，日志表几年就爆
 *   phone           VARCHAR(11)：手机号必须用字符串，用数字会丢前导 0、存不了 +86、没法 LIKE '138%'
 *   consult_count   INT：接诊量，这个字段故意【不建索引】，用来做索引对比实验
 *   status          TINYINT：0/1 状态，TINYINT 占 1 字节，比 INT 省 3 字节，百万行能省 300MB
 *   create_time     DATETIME：默认 CURRENT_TIMESTAMP，插入时不传自动填当前时间
 */
CREATE TABLE doctor (
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    name          VARCHAR(50)     NOT NULL                COMMENT '医生姓名',
    hospital      VARCHAR(100)    NOT NULL                COMMENT '所属医院',
    title         VARCHAR(20)     NOT NULL                COMMENT '职称：主任医师/副主任医师/主治医师',
    department    VARCHAR(50)     NOT NULL                COMMENT '科室',
    phone         VARCHAR(11)     NOT NULL                COMMENT '手机号',
    consult_count INT             NOT NULL DEFAULT 0      COMMENT '累计接诊量',
    status        TINYINT         NOT NULL DEFAULT 1      COMMENT '状态 1正常 0停用',
    create_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    -- 单列索引：按医院查询是最常见的筛选条件
    KEY idx_hospital (hospital),
    -- 联合索引：科室 + 状态，对应「查某科室在岗医生」这个真实场景
    KEY idx_department_status (department, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '医生表';

-- ------------------------------------------------------------
-- 初始化数据（8 条，覆盖不同医院/职称/科室，方便做分组统计）
-- ------------------------------------------------------------
INSERT INTO doctor (name, hospital, title, department, phone, consult_count, status) VALUES
('徐海燕', '市第一人民医院', '主任医师',   '心血管内科', '13800008801', 1280, 1),
('邓志强', '市第一人民医院', '副主任医师', '心血管内科', '13800008802',  860, 1),
('王丽娟', '市第一人民医院', '主治医师',   '呼吸内科',   '13800008803',  420, 1),
('李明轩', '市中心医院',     '主任医师',   '神经内科',   '13800008804', 1530, 1),
('张文博', '市中心医院',     '主治医师',   '神经内科',   '13800008805',  310, 0),
('陈晓雨', '市中心医院',     '副主任医师', '消化内科',   '13800008806',  690, 1),
('刘建国', '仁和中医医院',   '主任医师',   '中医内科',   '13800008807',  980, 1),
('赵梦琪', '仁和中医医院',   '主治医师',   '中医内科',   '13800008808',  250, 1);

-- ------------------------------------------------------------
-- 自检：确认数据进去了
-- ------------------------------------------------------------
SELECT '建库建表完成' AS msg, COUNT(*) AS doctor_count FROM doctor;
SELECT id, name, hospital, title, department, consult_count, status FROM doctor ORDER BY id;
