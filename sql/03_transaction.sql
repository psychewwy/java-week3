-- ============================================================
-- 事务与隔离级别实验
-- ⚠️ 这个脚本需要【两个会话窗口】配合（Navicat 开两个查询窗口，或两个客户端连接）
--    脚本里用「会话A」「会话B」标注，必须交替执行才能看到效果
-- ============================================================
USE demo_week3;

-- ============================================================
-- 一、先确认当前隔离级别
-- ============================================================
SELECT @@transaction_isolation AS 当前隔离级别;
-- MySQL 8 默认 REPEATABLE-READ
-- MySQL 5.7 及以前变量名是 @@tx_isolation

-- 修改隔离级别（只影响当前会话，断开就失效）
-- SET SESSION TRANSACTION ISOLATION LEVEL READ UNCOMMITTED;
-- SET SESSION TRANSACTION ISOLATION LEVEL READ COMMITTED;
-- SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ;
-- SET SESSION TRANSACTION ISOLATION LEVEL SERIALIZABLE;

-- 查看是不是自动提交（默认 1，即每条 SQL 自己就是一个事务）
SELECT @@autocommit;

-- ============================================================
-- 二、实验 1：脏读（只有 READ UNCOMMITTED 能演示出来）
-- ============================================================
/*
 * 准备：把两个会话都设成 READ UNCOMMITTED
 *      会话A: SET SESSION TRANSACTION ISOLATION LEVEL READ UNCOMMITTED;
 *      会话B: SET SESSION TRANSACTION ISOLATION LEVEL READ UNCOMMITTED;
 *
 * --- 会话 A ---
 * START TRANSACTION;
 * UPDATE doctor SET consult_count = 99999 WHERE id = 1;
 * -- 此时【没有提交】
 *
 * --- 会话 B ---
 * SELECT consult_count FROM doctor WHERE id = 1;
 * -- 读到 99999 ！这就是脏读：读到了别人未提交的数据
 *
 * --- 会话 A ---
 * ROLLBACK;   -- 回滚了
 *
 * --- 会话 B ---
 * SELECT consult_count FROM doctor WHERE id = 1;
 * -- 又变回 1280，说明刚才读到的是「幻影数据」
 *
 * 【结论】脏读的危害：基于错误数据做了决策，人家一回滚，你的判断全错。
 *        MySQL 默认的 REPEATABLE READ 不会出现这种情况。
 */

-- ============================================================
-- 三、实验 2：不可重复读（READ COMMITTED 下会发生）
-- ============================================================
/*
 * 准备：会话A 和 会话B 都设成 READ COMMITTED
 *
 * --- 会话 A ---
 * SET SESSION TRANSACTION ISOLATION LEVEL READ COMMITTED;
 * START TRANSACTION;
 * SELECT consult_count FROM doctor WHERE id = 2;      -- 读到 860
 *
 * --- 会话 B ---
 * SET SESSION TRANSACTION ISOLATION LEVEL READ COMMITTED;
 * UPDATE doctor SET consult_count = 1000 WHERE id = 2;
 * COMMIT;                                             -- B 提交了
 *
 * --- 会话 A ---
 * SELECT consult_count FROM doctor WHERE id = 2;      -- 读到 1000 ！
 * -- 同一个事务里读两次，结果不一样 → 不可重复读
 * COMMIT;
 *
 * 【和脏读的区别】这里 B 是提交过的真实数据，不是幻影。
 *   但站在 A 的角度，「同一个事务里数据居然变了」，破坏了事务的一致性视图。
 */

-- ============================================================
-- 四、实验 3：幻读（REPEATABLE READ 下，快照读不会幻读，当前读会）
-- ============================================================
/*
 * --- 会话 A ---
 * SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ;
 * START TRANSACTION;
 * SELECT COUNT(*) FROM doctor WHERE hospital = '仁和中医医院';   -- 2
 *
 * --- 会话 B ---
 * INSERT INTO doctor (name, hospital, title, department, phone, consult_count)
 * VALUES ('新来的', '仁和中医医院', '主治医师', '中医内科', '13800008899', 100);
 * COMMIT;
 *
 * --- 会话 A ---
 * SELECT COUNT(*) FROM doctor WHERE hospital = '仁和中医医院';   -- 还是 2（快照读，MVCC 保证）
 * SELECT COUNT(*) FROM doctor WHERE hospital = '仁和中医医院' FOR UPDATE;  -- 3！（当前读）
 * COMMIT;
 *
 * 【关键理解】InnoDB 的 REPEATABLE READ 靠 MVCC 实现「快照读」，
 *   普通 SELECT 读的是事务开始时的快照，所以看不到新插入的行。
 *   但加了 FOR UPDATE / LOCK IN SHARE MODE 就变成「当前读」，读最新数据，
 *   这时候幻读就出现了 —— InnoDB 用「间隙锁（Gap Lock）」来防，
 *   锁住范围不让别人插入。
 */

-- ============================================================
-- 五、事务的基本操作（自己练一遍）
-- ============================================================
START TRANSACTION;

UPDATE doctor SET consult_count = consult_count - 100 WHERE id = 1;
SELECT consult_count FROM doctor WHERE id = 1;      -- 事务内能看到变化

-- 二选一：
-- COMMIT;      -- 提交，变化永久生效
-- ROLLBACK;    -- 回滚，变化全部撤销

-- 提交或回滚之后，再查一次确认结果
SELECT consult_count FROM doctor WHERE id = 1;

-- ============================================================
-- 六、保存点（SAVEPOINT）：部分回滚
-- ============================================================
START TRANSACTION;
UPDATE doctor SET consult_count = 2000 WHERE id = 1;
SAVEPOINT sp1;                                       -- 打个标记
UPDATE doctor SET consult_count = 3000 WHERE id = 2;
ROLLBACK TO sp1;                                     -- 只回滚到 sp1，id=1 的修改保留
-- 此时：id=1 是 2000（保留），id=2 恢复原值（回滚）
COMMIT;

-- ============================================================
-- 七、事务不生效的 5 个坑（面试常问）
-- ============================================================
/*
 * 1. 表的引擎不是 InnoDB
 *    → MyISAM 根本不支持事务，执行 SHOW TABLE STATUS 看 Engine 字段
 *
 * 2. Spring 里方法不是 public
 *    → @Transactional 基于 AOP 代理，private/protected 方法代理不到
 *
 * 3. 同类内部调用
 *    → this.methodB() 不走代理，@Transactional 失效
 *    → 解决：注入自己、或用 AopContext.currentProxy()
 *
 * 4. 异常被自己 catch 掉了
 *    → Spring 看不到异常就不会回滚
 *    → 要么往外抛，要么手动 TransactionAspectSupport.currentTransactionStatus().setRollbackOnly()
 *
 * 5. 默认只对 RuntimeException 回滚
 *    → 抛受检异常（IOException 等）不会回滚
 *    → 必须写 @Transactional(rollbackFor = Exception.class)
 *
 * 补充：只读事务可以加 @Transactional(readOnly = true)，
 *      告诉数据库不用开事务日志，性能略好（查询接口常用）。
 */

-- ============================================================
-- 八、自检清单（能答出这 6 题就算过关）
-- ============================================================
/*
 * 1. ACID 分别靠什么机制保证？
 *    → A 靠 undo log，D 靠 redo log，I 靠锁 + MVCC，C 是前三者共同的结果
 *
 * 2. 脏读、不可重复读、幻读的区别？
 *    → 脏读=读到未提交；不可重复读=同事务两次读值不同（别人 UPDATE）；
 *      幻读=同事务两次读行数不同（别人 INSERT/DELETE）
 *
 * 3. MySQL 默认隔离级别是什么？为什么敢用这么高的级别？
 *    → REPEATABLE READ；因为用 MVCC 让读不加锁，读写不阻塞，性能损失小
 *
 * 4. undo log 和 redo log 的区别？
 *    → undo 记录「怎么撤销」（回滚 + MVCC 快照），redo 记录「怎么重做」（崩溃恢复）
 *
 * 5. 为什么 UPDATE ... SET x = x + 1 比「先查再写」安全？
 *    → 先查再写在并发下会丢更新；x = x + 1 是数据库原子操作，行锁保证正确
 *
 * 6. @Transactional 什么情况下会失效？
 *    → 非 public 方法、同类内部调用、异常被吞、引擎不支持、没开代理
 */
