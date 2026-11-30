package com.week3.jdbc;

import com.alibaba.druid.pool.DruidDataSourceFactory;

import javax.sql.DataSource;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Druid 连接池工具类。
 *
 * <p>【为什么必须用连接池】
 * 不用池子的话，每次操作都要走一遍：TCP 三次握手 → MySQL 认证 → 执行 → 断开。
 * 光建立连接就要十几到几十毫秒，一个接口查 5 次库，光连接就耗掉 100ms+。
 * 连接池预先建好一批连接反复用，把这块开销摊平到启动时的一次性成本。
 *
 * <p>【Druid vs HikariCP】
 * <table border="1">
 *   <tr><th></th><th>Druid</th><th>HikariCP</th></tr>
 *   <tr><td>性能</td><td>略低</td><td>更快（Spring Boot 2 默认）</td></tr>
 *   <tr><td>监控</td><td>强：自带 StatViewServlet，能看到慢 SQL、SQL 次数分布</td><td>弱</td></tr>
 *   <tr><td>国内使用率</td><td>很高（阿里系项目标配）</td><td>开源项目/外企较多</td></tr>
 * </table>
 * 你公司如果用了 `spring.datasource.druid.*` 这套配置，就是 Druid。
 *
 * <p>【使用方式】
 * <pre>
 * try (Connection conn = DruidUtil.getConnection()) {
 *     // 用完自动归还给池子（不是真的关闭 TCP）
 * }
 * </pre>
 * 必须用 try-with-resources，否则连接不还会把池子耗干，报「connection not available」。
 */
public final class DruidUtil {

    /** 单例数据源。volatile + 双重检查，保证多线程下只初始化一次 */
    private static volatile DataSource dataSource;

    private DruidUtil() {
        throw new AssertionError("工具类不允许实例化");
    }

    /**
     * 获取数据源（懒加载：第一次调用才初始化连接池）。
     *
     * <p>懒加载的好处：测试里可以先用 {@link #resetDataSource(DataSource)} 换成 H2，
     * 不会触发 MySQL 的初始化，也就不会因为本机没配密码而失败。
     */
    public static DataSource getDataSource() {
        if (dataSource == null) {
            synchronized (DruidUtil.class) {
                if (dataSource == null) {
                    dataSource = buildFromProperties();
                }
            }
        }
        return dataSource;
    }

    /**
     * 测试专用：替换数据源（比如换成 H2 内存库）。
     * 传 null 可以清空，下次 getDataSource() 会重新读配置文件。
     */
    public static void resetDataSource(DataSource ds) {
        dataSource = ds;
    }

    /** 从 classpath 的 druid.properties 建连接池 */
    private static DataSource buildFromProperties() {
        Properties props = new Properties();
        try (InputStream in = DruidUtil.class.getClassLoader()
                .getResourceAsStream("druid.properties")) {

            if (in == null) {
                throw new IllegalStateException(
                        "找不到 druid.properties，确认它在 src/main/resources 下");
            }
            props.load(in);

            // 允许用系统属性覆盖，好处是「密码不落文件」：
            //   -Ddb.password=xxx  -Ddb.username=xxx  -Ddb.url=xxx
            // 公司项目里密码一般放配置中心或环境变量，不会明文写进 properties。
            override(props, "password", System.getProperty("db.password"));
            override(props, "username", System.getProperty("db.username"));
            override(props, "url", System.getProperty("db.url"));

            return DruidDataSourceFactory.createDataSource(props);
        } catch (Exception e) {
            throw new IllegalStateException(
                    "初始化 Druid 连接池失败：" + e.getMessage()
                            + "\n请检查：① 是否已执行 sql/01_init.sql ② druid.properties 的 password 是否改过",
                    e);
        }
    }

    private static void override(Properties props, String key, String value) {
        if (value != null && !value.trim().isEmpty()) {
            props.setProperty(key, value);
        }
    }

    /**
     * 借一个连接。
     *
     * <p>⚠️ 必须 close()。这里的 close 不是关 TCP，是把连接「还」回池子。
     * 不还的话池子很快耗尽，后续请求全部卡在 maxWait 直到超时。
     */
    public static Connection getConnection() throws SQLException {
        return getDataSource().getConnection();
    }
}
