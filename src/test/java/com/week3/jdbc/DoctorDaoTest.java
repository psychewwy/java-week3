package com.week3.jdbc;

import com.week3.model.Doctor;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DoctorDao 的单元测试，用 H2 内存库代替 MySQL。
 *
 * <p>【为什么不直连 MySQL 跑测试】
 * <ol>
 *   <li>依赖环境：别人 clone 下来没装 MySQL 就跑不了测试</li>
 *   <li>数据脏：测试会改真实数据，跑几次就乱了</li>
 *   <li>慢：每次建连接 + 清表，几十毫秒，几百个测试就是分钟级</li>
 * </ol>
 * H2 在内存里跑，启动 0 成本，进程退出数据自动消失。
 *
 * <p>【H2 和 MySQL 的 DDL 差异】
 * <pre>
 * MySQL：BIGINT UNSIGNED AUTO_INCREMENT ... ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
 * H2   ：BIGINT AUTO_INCREMENT（不支持 UNSIGNED，也没有 ENGINE/CHARSET）
 * </pre>
 * 所以测试里要单独写一份 H2 版 DDL，不能直接复用 01_init.sql。
 * 开 {@code MODE=MySQL} 是为了让 H2 认 MySQL 的语法习惯（比如 AUTO_INCREMENT、反引号）。
 */
@DisplayName("DoctorDao 增删改查")
class DoctorDaoTest {

    private DoctorDao dao;

    /**
     * 每个测试方法执行前都会跑一次：
     * 建一个新的内存库 → 建表 → 塞 3 条初始数据。
     * 这样每个测试互不影响，随便改数据都不会污染下一个测试。
     */
    @BeforeEach
    void setUp() throws SQLException {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:doctor_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        ds.setUser("sa");
        ds.setPassword("");

        // 把 DruidUtil 的数据源换掉（生产代码一行不用改，这就是面向接口的好处）
        DruidUtil.resetDataSource(ds);

        try (Connection conn = ds.getConnection(); Statement st = conn.createStatement()) {
            st.execute("DROP TABLE IF EXISTS doctor");
            st.execute("CREATE TABLE doctor ("
                    + "  id BIGINT AUTO_INCREMENT PRIMARY KEY,"
                    + "  name VARCHAR(50) NOT NULL,"
                    + "  hospital VARCHAR(100) NOT NULL,"
                    + "  title VARCHAR(20) NOT NULL,"
                    + "  department VARCHAR(50) NOT NULL,"
                    + "  phone VARCHAR(11) NOT NULL,"
                    + "  consult_count INT NOT NULL DEFAULT 0,"
                    + "  status TINYINT NOT NULL DEFAULT 1,"
                    + "  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                    + ")");
            st.execute("INSERT INTO doctor (name, hospital, title, department, phone, consult_count, status) "
                    + "VALUES ('徐海燕', '市第一人民医院', '主任医师', '心血管内科', '13800008801', 1280, 1)");
            st.execute("INSERT INTO doctor (name, hospital, title, department, phone, consult_count, status) "
                    + "VALUES ('邓志强', '市第一人民医院', '副主任医师', '心血管内科', '13800008802', 860, 1)");
            st.execute("INSERT INTO doctor (name, hospital, title, department, phone, consult_count, status) "
                    + "VALUES ('李明轩', '市中心医院', '主任医师', '神经内科', '13800008804', 1530, 0)");
        }

        dao = new DoctorDao();
    }

    @Test
    @DisplayName("插入：返回自增 id，并回填到对象上")
    void insert() throws SQLException {
        Doctor d = new Doctor("王丽娟", "市第一人民医院", "主治医师",
                "呼吸内科", "13800008803", 420);

        Long id = dao.insert(d);

        assertNotNull(id);
        assertEquals(4L, id.longValue());
        assertEquals(id, d.getId(), "插入后对象里的 id 也应该被回填");
        assertEquals(4L, dao.count());
    }

    @Test
    @DisplayName("按 id 查：存在返回对象，不存在返回 empty")
    void findById() throws SQLException {
        Optional<Doctor> found = dao.findById(1L);
        assertTrue(found.isPresent());
        assertEquals("徐海燕", found.get().getName());
        assertEquals(1280, found.get().getConsultCount().intValue());
        assertNotNull(found.get().getCreateTime(), "create_time 应该有默认值");

        Optional<Doctor> missing = dao.findById(999L);
        assertFalse(missing.isPresent());
    }

    @Test
    @DisplayName("更新：标题和接诊量都改掉")
    void update() throws SQLException {
        Doctor d = dao.findById(1L).orElseThrow(IllegalStateException::new);
        d.setTitle("副主任医师");
        d.setConsultCount(1300);

        int rows = dao.update(d);

        assertEquals(1, rows);
        Doctor after = dao.findById(1L).orElseThrow(IllegalStateException::new);
        assertEquals("副主任医师", after.getTitle());
        assertEquals(1300, after.getConsultCount().intValue());
    }

    @Test
    @DisplayName("单字段累加：并发安全的 += 写法")
    void increaseConsultCount() throws SQLException {
        dao.increaseConsultCount(1L, 10);
        dao.increaseConsultCount(1L, 5);

        Doctor after = dao.findById(1L).orElseThrow(IllegalStateException::new);
        assertEquals(1295, after.getConsultCount().intValue());
    }

    @Test
    @DisplayName("删除：影响行数 1，总数减 1")
    void delete() throws SQLException {
        int rows = dao.deleteById(2L);
        assertEquals(1, rows);
        assertEquals(2L, dao.count());
        assertFalse(dao.findById(2L).isPresent());

        // 删不存在的 id，影响行数是 0 而不是抛异常
        assertEquals(0, dao.deleteById(999L));
    }

    @Test
    @DisplayName("按医院查：只返回该医院的，按接诊量降序")
    void findByHospital() throws SQLException {
        List<Doctor> list = dao.findByHospital("市第一人民医院");
        assertEquals(2, list.size());
        assertEquals("徐海燕", list.get(0).getName());   // 1280 > 860
        assertEquals("邓志强", list.get(1).getName());

        assertEquals(0, dao.findByHospital("不存在的医院").size());
    }

    @Test
    @DisplayName("批量插入：一次插 2 条")
    void insertBatch() throws SQLException {
        List<Doctor> batch = Arrays.asList(
                new Doctor("刘建国", "仁和中医医院", "主任医师", "中医内科", "13800008807", 980),
                new Doctor("赵梦琪", "仁和中医医院", "主治医师", "中医内科", "13800008808", 250));

        int inserted = dao.insertBatch(batch);

        assertEquals(2, inserted);
        assertEquals(5L, dao.count());
    }

    @Test
    @DisplayName("查全部：按 id 升序返回")
    void findAll() throws SQLException {
        List<Doctor> all = dao.findAll();
        assertEquals(3, all.size());
        assertEquals(1L, all.get(0).getId().longValue());
        assertEquals(3L, all.get(2).getId().longValue());
    }

    @Test
    @DisplayName("SQL 注入防御：用参数绑定，名字里带引号也不会破坏 SQL")
    void sqlInjectionSafe() throws SQLException {
        // 如果用字符串拼接，这个 name 会把 WHERE 条件改掉，查出全表
        String evilName = "x' OR '1'='1";

        Doctor d = new Doctor(evilName, "测试医院", "主治医师",
                "测试科", "13800009999", 0);
        dao.insert(d);

        List<Doctor> result = dao.findByHospital("测试医院");
        assertEquals(1, result.size(), "只应该查到刚插的这 1 条");
        assertEquals(evilName, result.get(0).getName());
    }

    @Test
    @DisplayName("查询不存在的表：应该抛 SQLException，而不是静默失败")
    void tableNotExists() {
        assertThrows(SQLException.class, () -> {
            try (Connection conn = DruidUtil.getConnection();
                 Statement st = conn.createStatement()) {
                st.executeQuery("SELECT * FROM not_exists_table");
            }
        });
    }
}
