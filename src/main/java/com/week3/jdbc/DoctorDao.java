package com.week3.jdbc;

import com.week3.model.Doctor;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 医生表 DAO：JDBC 增删改查的完整实现。
 *
 * <p>【JDBC 操作的固定五步，所有增删改查都是这个骨架】
 * <pre>
 * 1. 拿连接      Connection conn = DruidUtil.getConnection()
 * 2. 写 SQL      字符串，用 ? 占位
 * 3. 预编译      PreparedStatement ps = conn.prepareStatement(sql)
 * 4. 填参数      ps.setXxx(1, value)   —— 下标从 1 开始，不是 0！
 * 5. 执行 + 处理结果
 *                insert/update/delete → ps.executeUpdate() 返回影响行数
 *                select               → ps.executeQuery() 返回 ResultSet，要遍历
 * </pre>
 *
 * <p>【为什么必须用 PreparedStatement，不用 Statement】
 * <pre>
 * // ❌ 拼接字符串：SQL 注入
 * String sql = "SELECT * FROM doctor WHERE name = '" + name + "'";
 * // 传 name = "x' OR '1'='1" 就把全表查出来了
 *
 * // ✅ 占位符：参数被当成「值」，永远不参与 SQL 语法解析
 * String sql = "SELECT * FROM doctor WHERE name = ?";
 * </pre>
 * 除了安全，PreparedStatement 还有性能优势：同一条 SQL 预编译一次可以复用执行计划。
 *
 * <p>【和 MyBatis 的关系】
 * MyBatis 底层就是这套东西，只是帮你把「填参数」和「ResultSet 转对象」自动化了。
 * 看懂这个类，MyBatis 的 XML 里那些 {@code #{}} 和 resultMap 就都不神秘了。
 */
public class DoctorDao {

    // ================================================================
    // 一、新增
    // ================================================================

    /**
     * 新增医生，返回数据库生成的自增主键。
     *
     * <p>【怎么拿到自增 id】{@code Statement.RETURN_GENERATED_KEYS}，
     * 执行后从 {@code getGeneratedKeys()} 取。MyBatis 的 {@code useGeneratedKeys="true"} 就是这个。
     */
    public Long insert(Doctor doctor) throws SQLException {
        String sql = "INSERT INTO doctor (name, hospital, title, department, phone, consult_count, status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DruidUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, doctor.getName());
            ps.setString(2, doctor.getHospital());
            ps.setString(3, doctor.getTitle());
            ps.setString(4, doctor.getDepartment());
            ps.setString(5, doctor.getPhone());
            ps.setInt(6, doctor.getConsultCount() == null ? 0 : doctor.getConsultCount());
            ps.setInt(7, doctor.getStatus() == null ? 1 : doctor.getStatus());

            int rows = ps.executeUpdate();
            if (rows == 0) {
                return null;
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    Long id = keys.getLong(1);
                    doctor.setId(id);
                    return id;
                }
            }
            return null;
        }
    }

    /**
     * 批量插入。
     *
     * <p>【为什么批量快】不开 addBatch 的话，1000 条就是 1000 次网络往返；
     * 开了之后攒够一批一次性发过去。配合 url 里的 {@code rewriteBatchedStatements=true}
     * 才能拼成一条大 INSERT，性能能差出几十倍。
     */
    public int insertBatch(List<Doctor> doctors) throws SQLException {
        String sql = "INSERT INTO doctor (name, hospital, title, department, phone, consult_count, status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DruidUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            for (Doctor d : doctors) {
                ps.setString(1, d.getName());
                ps.setString(2, d.getHospital());
                ps.setString(3, d.getTitle());
                ps.setString(4, d.getDepartment());
                ps.setString(5, d.getPhone());
                ps.setInt(6, d.getConsultCount() == null ? 0 : d.getConsultCount());
                ps.setInt(7, d.getStatus() == null ? 1 : d.getStatus());
                ps.addBatch();          // 攒起来，先不发
            }
            int[] results = ps.executeBatch();   // 一次性发出去
            int total = 0;
            for (int r : results) {
                total += Math.max(r, 0);
            }
            return total;
        }
    }

    // ================================================================
    // 二、删除
    // ================================================================

    /**
     * 按 id 删除（物理删除）。
     *
     * <p>⚠️ 真实项目里几乎不用 DELETE。你们公司用的应该是**逻辑删除**：
     * {@code UPDATE doctor SET status = 0 WHERE id = ?}，或者 {@code del_flag = 1}。
     * 原因是数据要留痕、要能恢复、外键还要维护。
     */
    public int deleteById(Long id) throws SQLException {
        String sql = "DELETE FROM doctor WHERE id = ?";
        try (Connection conn = DruidUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate();
        }
    }

    // ================================================================
    // 三、修改
    // ================================================================

    /**
     * 按 id 更新医生信息（全字段更新）。
     *
     * <p>【全量更新 vs 选择性更新】
     * 这里是全量：每个字段都 set，传进来的对象是什么就覆盖成什么。
     * 真实项目更常用「选择性更新」——只更新非 null 字段，否则前端没传的字段会被清空。
     * MyBatis 的 {@code <set><if test="name != null">...} 就是干这个的。
     */
    public int update(Doctor doctor) throws SQLException {
        String sql = "UPDATE doctor SET name = ?, hospital = ?, title = ?, department = ?, "
                + "phone = ?, consult_count = ?, status = ? WHERE id = ?";

        try (Connection conn = DruidUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, doctor.getName());
            ps.setString(2, doctor.getHospital());
            ps.setString(3, doctor.getTitle());
            ps.setString(4, doctor.getDepartment());
            ps.setString(5, doctor.getPhone());
            ps.setInt(6, doctor.getConsultCount() == null ? 0 : doctor.getConsultCount());
            ps.setInt(7, doctor.getStatus() == null ? 1 : doctor.getStatus());
            ps.setLong(8, doctor.getId());
            return ps.executeUpdate();
        }
    }

    /** 只更新接诊量（单字段更新的典型场景：每次问诊 +1） */
    public int increaseConsultCount(Long id, int delta) throws SQLException {
        // 注意用 consult_count = consult_count + ?，不是先查再写：
        // 后者在并发下会丢更新（两个线程都读到 100，都写 101，实际应该是 102）
        String sql = "UPDATE doctor SET consult_count = consult_count + ? WHERE id = ?";
        try (Connection conn = DruidUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, delta);
            ps.setLong(2, id);
            return ps.executeUpdate();
        }
    }

    // ================================================================
    // 四、查询
    // ================================================================

    /** 按 id 查单个，返回 Optional（查不到是正常业务情况，不该抛异常） */
    public Optional<Doctor> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM doctor WHERE id = ?";
        try (Connection conn = DruidUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    /** 查全部，按 id 升序 */
    public List<Doctor> findAll() throws SQLException {
        String sql = "SELECT * FROM doctor ORDER BY id";
        List<Doctor> list = new ArrayList<>();
        try (Connection conn = DruidUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    /** 按医院查（演示条件查询 + 索引使用场景） */
    public List<Doctor> findByHospital(String hospital) throws SQLException {
        String sql = "SELECT * FROM doctor WHERE hospital = ? ORDER BY consult_count DESC";
        List<Doctor> list = new ArrayList<>();
        try (Connection conn = DruidUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, hospital);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    /** 总数 */
    public long count() throws SQLException {
        String sql = "SELECT COUNT(*) FROM doctor";
        try (Connection conn = DruidUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getLong(1) : 0;
        }
    }

    // ================================================================
    // 五、ResultSet → 对象（这块逻辑 MyBatis 帮你做了）
    // ================================================================

    /**
     * 一行记录映射成一个 Doctor。
     *
     * <p>【为什么要单独抽出来】每个查询方法都要干同样的事，
     * 抽成一个方法，将来加字段只改这里。MyBatis 把这个过程叫 resultMap。
     *
     * <p>【列名 vs 属性名】这里按**数据库列名**取值（下划线风格 consult_count），
     * 而 Java 属性是驼峰（consultCount）。MyBatis 里要开
     * {@code mapUnderscoreToCamelCase=true} 才能自动映射，否则要用 resultMap 手动写。
     * 这就是「为什么我实体类字段名对上了，查出来还是 null」的经典原因。
     */
    private Doctor mapRow(ResultSet rs) throws SQLException {
        Doctor d = new Doctor();
        d.setId(rs.getLong("id"));
        d.setName(rs.getString("name"));
        d.setHospital(rs.getString("hospital"));
        d.setTitle(rs.getString("title"));
        d.setDepartment(rs.getString("department"));
        d.setPhone(rs.getString("phone"));
        d.setConsultCount(rs.getInt("consult_count"));
        d.setStatus(rs.getInt("status"));

        // DATETIME → LocalDateTime：JDBC 4.2 之前只能用 java.util.Date，
        // 现在推荐 getTimestamp().toLocalDateTime()，避免时区和可变对象问题
        Timestamp ts = rs.getTimestamp("create_time");
        d.setCreateTime(ts == null ? null : ts.toLocalDateTime());
        return d;
    }
}
