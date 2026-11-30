-- ============================================================
-- 索引实验：验证「什么时候走索引、什么时候失效」
-- 前提：先执行 01_init.sql 建好 demo_week3.doctor（8 条数据）
-- ============================================================
USE demo_week3;

-- ============================================================
-- 一、先看表上有哪些索引
-- ============================================================
SHOW INDEX FROM doctor;
/*
 * 应该看到三个：
 *   PRIMARY                  → 主键索引（id），叫聚簇索引
 *   idx_hospital             → 普通二级索引
 *   idx_department_status    → 联合索引 (department, status)
 *
 * 【聚簇索引 vs 二级索引】这是理解 InnoDB 的关键：
 *   - 聚簇索引的叶子节点存的是「整行数据」
 *   - 二级索引的叶子节点存的是「索引列 + 主键值」
 *   所以通过二级索引查非索引列，要先查二级索引拿到 id，
 *   再回聚簇索引查整行 —— 这叫「回表」。
 */

-- ============================================================
-- 二、EXPLAIN 基础：看懂这五个字段就够了
-- ============================================================
EXPLAIN SELECT * FROM doctor WHERE hospital = '市中心医院';
/*
 * 重点看这几个字段：
 *   type    访问类型，从好到坏：const > eq_ref > ref > range > index > ALL
 *           ALL 就是全表扫描，必须优化
 *   key     实际用了哪个索引。NULL = 没走索引
 *   rows    预估要扫描多少行。越小越好
 *   filtered 过滤后剩余百分比
 *   Extra   额外信息，最重要的两个：
 *             Using index       → 覆盖索引，不用回表（好）
 *             Using filesort    → 额外排序，没走索引排序（要优化）
 *             Using temporary   → 用了临时表（GROUP BY 常见，要优化）
 *             Using where       → 存储引擎返回后再过滤（正常）
 */

-- ============================================================
-- 三、实验 1：有索引 vs 没索引
-- ============================================================
-- ① hospital 有索引 → type=ref，rows 很小
EXPLAIN SELECT id, name FROM doctor WHERE hospital = '市中心医院';

-- ② consult_count 没索引 → type=ALL，扫描全表
EXPLAIN SELECT id, name FROM doctor WHERE consult_count = 1280;

-- 想看得更明显？把数据造到 10 万行再对比（8 行数据优化器可能直接全表扫，因为全表更快）
-- 下面这段可以单独跑，跑完删掉测试数据
/*
INSERT INTO doctor (name, hospital, title, department, phone, consult_count, status)
SELECT CONCAT('测试医生', n), CONCAT('测试医院', n % 50), '主治医师',
       CONCAT('测试科室', n % 20), CONCAT('139', LPAD(n, 8, '0')), n % 3000, 1
FROM (
    SELECT (a.n + b.n * 10 + c.n * 100 + d.n * 1000 + e.n * 10000) AS n
    FROM (SELECT 0 n UNION SELECT 1 UNION SELECT 2 UNION SELECT 3 UNION SELECT 4
          UNION SELECT 5 UNION SELECT 6 UNION SELECT 7 UNION SELECT 8 UNION SELECT 9) a
    CROSS JOIN (SELECT 0 n UNION SELECT 1 UNION SELECT 2 UNION SELECT 3 UNION SELECT 4
          UNION SELECT 5 UNION SELECT 6 UNION SELECT 7 UNION SELECT 8 UNION SELECT 9) b
    CROSS JOIN (SELECT 0 n UNION SELECT 1 UNION SELECT 2 UNION SELECT 3 UNION SELECT 4
          UNION SELECT 5 UNION SELECT 6 UNION SELECT 7 UNION SELECT 8 UNION SELECT 9) c
    CROSS JOIN (SELECT 0 n UNION SELECT 1 UNION SELECT 2 UNION SELECT 3 UNION SELECT 4
          UNION SELECT 5 UNION SELECT 6 UNION SELECT 7 UNION SELECT 8 UNION SELECT 9) d
    CROSS JOIN (SELECT 0 n UNION SELECT 1 UNION SELECT 2 UNION SELECT 3 UNION SELECT 4
          UNION SELECT 5 UNION SELECT 6 UNION SELECT 7 UNION SELECT 8 UNION SELECT 9) e
) t;

-- 造完数据再看对比，差别就很明显了：
EXPLAIN SELECT * FROM doctor WHERE hospital = '测试医院1';        -- type=ref
EXPLAIN SELECT * FROM doctor WHERE consult_count = 1280;          -- type=ALL

-- 用完清理
-- DELETE FROM doctor WHERE name LIKE '测试医生%';
*/

-- ============================================================
-- 四、实验 2：最左前缀原则（联合索引 idx_department_status）
-- ============================================================
-- 联合索引 (department, status) 相当于建了 (department) 和 (department, status) 两个索引，
-- 但**不会**建 (status) 或 (status, department)。

-- ✅ 命中：用到 department（最左列）
EXPLAIN SELECT * FROM doctor WHERE department = '神经内科';

-- ✅ 完全命中：department + status 都用上
EXPLAIN SELECT * FROM doctor WHERE department = '神经内科' AND status = 1;

-- ⚠️ 部分命中：只用到 department，status 只做过滤
EXPLAIN SELECT * FROM doctor WHERE department = '神经内科' AND title = '主任医师';

-- ❌ 失效：跳过最左列直接查 status
EXPLAIN SELECT * FROM doctor WHERE status = 1;
-- key 应该是 NULL，type=ALL

-- ⚠️ 范围查询会截断后续列：
-- department = 'x' AND status > 1，status 只能用于过滤，不能用于定位
EXPLAIN SELECT * FROM doctor WHERE department = '神经内科' AND status > 0;

-- ============================================================
-- 五、实验 3：六种索引失效场景（全部实测一遍）
-- ============================================================

-- ① 在索引列上用函数
-- ❌ 失效：MySQL 无法对索引列做运算后还走索引
EXPLAIN SELECT * FROM doctor WHERE YEAR(create_time) = 2026;
-- ✅ 改写成范围查询，就能走索引（前提是 create_time 上有索引）
EXPLAIN SELECT * FROM doctor WHERE create_time >= '2026-01-01' AND create_time < '2027-01-01';

-- ② 隐式类型转换（最隐蔽，数据量小时完全正常，几十万行突然变慢）
-- phone 是 VARCHAR(11)
-- ❌ 传数字：MySQL 把列转成数字比较，等于在列上套了函数
EXPLAIN SELECT * FROM doctor WHERE phone = 13800008801;
-- ✅ 传字符串
EXPLAIN SELECT * FROM doctor WHERE phone = '13800008801';
-- 反过来：如果列是 INT，传字符串 '138' 仍然走索引（数字列转字符串是安全的）

-- ③ LIKE 前置百分号
-- name 没建索引，这里换成 hospital 演示（有索引）
-- ❌ 失效：前置 % 无法利用索引的有序性
EXPLAIN SELECT * FROM doctor WHERE hospital LIKE '%中心%';
-- ✅ 走索引：后置 % 可以（范围扫描）
EXPLAIN SELECT * FROM doctor WHERE hospital LIKE '市中心%';

-- ④ OR 连接非索引列
-- ❌ hospital 有索引，consult_count 没有 → 整体退化为全表扫描
EXPLAIN SELECT * FROM doctor WHERE hospital = '市中心医院' OR consult_count = 1280;
-- ✅ 两边都有索引才可能走索引合并
EXPLAIN SELECT * FROM doctor WHERE hospital = '市中心医院' OR department = '神经内科';

-- ⑤ 不等于、NOT IN、IS NOT NULL 通常不走索引
EXPLAIN SELECT * FROM doctor WHERE hospital != '市中心医院';
-- 因为「不等于」意味着要扫描大部分数据，优化器判断直接全表更快

-- ⑥ 区分度太低（性别、状态这种只有几个值的列）
-- status 只有 0/1，即使建了索引优化器也可能不用
-- 经验值：区分度低于 10% 的列，建索引意义不大

-- ============================================================
-- 六、实验 4：覆盖索引（避免回表）
-- ============================================================
-- ❌ 回表：SELECT * 要拿整行，二级索引里只有 id 和索引列
EXPLAIN SELECT * FROM doctor WHERE hospital = '市中心医院';
-- Extra 里没有 Using index

-- ✅ 覆盖索引：查的列全在索引里，不用回表
EXPLAIN SELECT id, hospital FROM doctor WHERE hospital = '市中心医院';
-- Extra 里应该出现 Using index

-- 这个差别在百万行表上就是「几毫秒」和「几百毫秒」的差距，
-- 所以真实项目里很少写 SELECT *，都是明确列出需要的列。

-- ============================================================
-- 七、实验 5：ORDER BY 有没有走索引
-- ============================================================
-- ❌ Using filesort：排序字段没索引
EXPLAIN SELECT * FROM doctor ORDER BY consult_count DESC;

-- ✅ 走索引排序：排序字段是联合索引的一部分时（department 等值 + status 排序）
EXPLAIN SELECT * FROM doctor WHERE department = '神经内科' ORDER BY status;

-- ============================================================
-- 八、自检清单：能答出这 8 题就算过关（考核项 3）
-- ============================================================
/*
 * 1. 聚簇索引和二级索引的叶子节点分别存什么？
 *    → 聚簇存整行；二级存「索引列 + 主键」
 *
 * 2. 什么是回表？怎么避免？
 *    → 二级索引查到主键后回聚簇索引取整行；用覆盖索引避免
 *
 * 3. 为什么手机号不能用 INT 存？
 *    → 丢前导 0、存不了 +86、无法 LIKE '138%'、INT 上限 21 亿会溢出
 *
 * 4. 联合索引 (a,b,c)，哪些查询能用上？
 *    → a、a+b、a+b+c 能；b、c、b+c 不能（最左前缀）
 *
 * 5. 为什么 WHERE phone = 13800008888 索引失效？
 *    → 隐式类型转换，MySQL 把 varchar 列转成数字，等于在列上做函数运算
 *
 * 6. 索引是不是越多越好？
 *    → 不是。每个索引都会拖慢 INSERT/UPDATE/DELETE，还要占磁盘
 *
 * 7. 为什么 LIKE '%关键词' 不走索引，'关键词%' 走？
 *    → B+ 树按前缀有序排列，前置 % 无法定位起点
 *
 * 8. EXPLAIN 里 type=ALL 和 Extra=Using filesort 分别什么意思？
 *    → ALL=全表扫描；Using filesort=没有用索引排序，额外做了一次排序
 */
