package com.week3.tx;

import com.week3.jdbc.DruidUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * 数据库事务：ACID、隔离级别、手动事务的写法。
 *
 * <p>【ACID 一句话版】
 * <table border="1">
 *   <tr><th>特性</th><th>含义</th><th>靠什么保证</th></tr>
 *   <tr><td>原子性 A</td><td>一组操作要么全成功、要么全失败</td><td>undo log（回滚日志）</td></tr>
 *   <tr><td>一致性 C</td><td>转账前后总额不变，约束不被破坏</td><td>是 A/I/D 的结果，不是独立机制</td></tr>
 *   <tr><td>隔离性 I</td><td>并发事务之间互不干扰</td><td>锁 + MVCC</td></tr>
 *   <tr><td>持久性 D</td><td>提交了就永久生效，断电也不丢</td><td>redo log（重做日志）</td></tr>
 * </table>
 *
 * <p>【隔离级别与三种并发问题】
 * <table border="1">
 *   <tr><th>级别</th><th>脏读</th><th>不可重复读</th><th>幻读</th><th>MySQL 默认</th></tr>
 *   <tr><td>READ UNCOMMITTED</td><td>会</td><td>会</td><td>会</td><td></td></tr>
 *   <tr><td>READ COMMITTED</td><td>不会</td><td>会</td><td>会</td><td>Oracle 默认</td></tr>
 *   <tr><td>REPEATABLE READ</td><td>不会</td><td>不会</td><td>会（InnoDB 用间隙锁基本避免）</td><td>✅</td></tr>
 *   <tr><td>SERIALIZABLE</td><td>不会</td><td>不会</td><td>不会</td><td></td></tr>
 * </table>
 * 级别越高越安全，但并发能力越差。MySQL InnoDB 默认 REPEATABLE READ，
 * 通过 MVCC（多版本并发控制）让读不加锁，所以性能并不差。
 *
 * <p>【三种问题的通俗解释】
 * <ul>
 *   <li><b>脏读</b>：读到了别人还没提交的数据，人家一回滚，你手里的就是假数据</li>
 *   <li><b>不可重复读</b>：同一个事务里读两次，结果不一样（别人在中间改了）</li>
 *   <li><b>幻读</b>：同一个事务里查两次，第二次多出几行（别人在中间插了）</li>
 * </ul>
 */
public class TransactionDemo {

    /**
     * 校验转账参数：源医生接诊量必须够扣。
     * 不够就抛异常，让事务回滚。
     */
    private static void checkEnough(Connection conn, Long fromId, int amount) throws SQLException {
        String sql = "SELECT consult_count FROM doctor WHERE id = ? FOR UPDATE";
        // 【FOR UPDATE】行锁：锁住这一行，别的事务改不了，防止并发下的超扣。
        // 不加的话，两个线程同时读到 100，都判断「够扣」，最后扣成 -100。
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, fromId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("医生不存在，id=" + fromId);
                }
                int current = rs.getInt(1);
                if (current < amount) {
                    throw new IllegalStateException(
                            "接诊量不足：当前 " + current + "，需要转出 " + amount);
                }
            }
        }
    }

    /**
     * 【标准事务模板】把接诊量从一个医生转给另一个医生。
     *
     * <p>⚠️ 这段模板要背下来，所有需要事务的地方都是这个结构：
     * <pre>
     * Connection conn = null;
     * try {
     *     conn = 池.getConnection();
     *     conn.setAutoCommit(false);       // 关闭自动提交 = 开启事务
     *     ... 多条 SQL ...
     *     conn.commit();                   // 全部成功才提交
     * } catch (Exception e) {
     *     conn.rollback();                 // 任何一步失败全部撤销
     *     throw e;
     * } finally {
     *     conn.setAutoCommit(true);        // 恢复默认，否则连接还回池子还是「事务中」状态
     *     conn.close();                    // 还回池子
     * }
     * </pre>
     */
    public void transferConsult(Long fromId, Long toId, int amount) throws SQLException {
        Connection conn = null;
        try {
            conn = DruidUtil.getConnection();
            conn.setAutoCommit(false);       // ① 开启事务

            // ② 校验（带行锁）
            checkEnough(conn, fromId, amount);

            // ③ 扣减
            updateCount(conn, fromId, -amount);
            // ④ 增加
            updateCount(conn, toId, amount);

            conn.commit();                   // ⑤ 全部成功，提交
            System.out.println("  事务提交成功：" + fromId + " → " + toId + " 转移 " + amount);
        } catch (Exception e) {
            if (conn != null) {
                conn.rollback();             // ⑥ 任何异常，全部回滚
                System.out.println("  事务已回滚：" + e.getMessage());
            }
            throw e;
        } finally {
            if (conn != null) {
                conn.setAutoCommit(true);    // ⑦ 恢复连接状态
                conn.close();                // ⑧ 还给池子
            }
        }
    }

    private void updateCount(Connection conn, Long id, int delta) throws SQLException {
        String sql = "UPDATE doctor SET consult_count = consult_count + ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, delta);
            ps.setLong(2, id);
            int rows = ps.executeUpdate();
            if (rows != 1) {
                throw new SQLException("更新失败，影响行数=" + rows + "，id=" + id);
            }
        }
    }

    /** 查询当前接诊量，用于验证事务效果 */
    private int queryCount(Long id) throws SQLException {
        String sql = "SELECT consult_count FROM doctor WHERE id = ?";
        try (Connection conn = DruidUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        }
    }

    public static void main(String[] args) {
        TransactionDemo demo = new TransactionDemo();

        System.out.println("===== 事务演示：接诊量转移 =====");

        try {
            // ---------- 场景 1：正常提交 ----------
            System.out.println("\n[场景 1] A 转 100 给 B（余额充足）");
            int before1 = demo.queryCount(1L);
            int before2 = demo.queryCount(2L);
            System.out.println("  转账前：id=1 → " + before1 + "，id=2 → " + before2);

            demo.transferConsult(1L, 2L, 100);

            System.out.println("  转账后：id=1 → " + demo.queryCount(1L)
                    + "，id=2 → " + demo.queryCount(2L));
            System.out.println("  总额校验：" + (demo.queryCount(1L) + demo.queryCount(2L))
                    + "（应该和转账前一样："
                    + (before1 + before2) + "）");

            // ---------- 场景 2：余额不足，回滚 ----------
            System.out.println("\n[场景 2] A 转 999999 给 B（余额不足，应该回滚）");
            int a1 = demo.queryCount(1L);
            int a2 = demo.queryCount(2L);
            System.out.println("  操作前：id=1 → " + a1 + "，id=2 → " + a2);

            try {
                demo.transferConsult(1L, 2L, 999999);
            } catch (Exception e) {
                System.out.println("  预期内的失败：" + e.getMessage());
            }

            System.out.println("  操作后：id=1 → " + demo.queryCount(1L)
                    + "，id=2 → " + demo.queryCount(2L));
            System.out.println("  ✅ 两个值都没变，说明第一条 UPDATE 虽然执行了但被回滚了");
            System.out.println("     这就是原子性：要么全成功，要么全失败，没有中间状态");

            // ---------- 场景 3：演示事务不生效的坑 ----------
            System.out.println("\n===== 事务不生效的三个常见原因 =====");
            System.out.println("  1. 方法不是 public（Spring AOP 代理不生效）");
            System.out.println("  2. 同类内部直接调用（this.method()，不走代理，@Transactional 失效）");
            System.out.println("  3. 异常被 catch 吞掉了，Spring 不知道要回滚");
            System.out.println("     → 默认只对 RuntimeException 回滚，受检异常要写 @Transactional(rollbackFor = Exception.class)");
            System.out.println("  4. 数据库引擎不是 InnoDB（MyISAM 不支持事务）");

        } catch (Exception e) {
            System.err.println("❌ 演示中断：" + e.getMessage());
            System.err.println("   先确认已执行 sql/01_init.sql，且 druid.properties 密码正确");
        }
    }
}
