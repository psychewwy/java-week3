package com.week3.jdbc;

import com.week3.model.Doctor;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 【考核项 2】用 JDBC + Druid 实现简单的增删改查程序。
 *
 * <p>【运行前必须做两件事】
 * <ol>
 *   <li>在 Navicat 里执行 {@code sql/01_init.sql}，建出 {@code demo_week3} 库和 doctor 表</li>
 *   <li>打开 {@code src/main/resources/druid.properties}，把 password 改成你的 MySQL 密码</li>
 * </ol>
 *
 * <p>【跑法】
 * <pre>
 * # 方式一：密码写在配置文件里
 * mvn exec:java -Dexec.mainClass=com.week3.jdbc.JdbcCrudDemo
 *
 * # 方式二：命令行临时传密码，不用改文件（推荐）
 * mvn exec:java -Dexec.mainClass=com.week3.jdbc.JdbcCrudDemo -Ddb.password=你的密码
 * </pre>
 *
 * <p>【完整演示顺序】
 * 查全部 → 新增 → 按 id 查 → 修改 → 单字段累加 → 按条件查 → 批量插入
 * → 查询结果用 Stream 加工 → 删除 → 统计
 */
public class JdbcCrudDemo {

    public static void main(String[] args) {

        DoctorDao dao = new DoctorDao();

        // ---------- 0. 先确认能连上 ----------
        try (Connection conn = DruidUtil.getConnection()) {
            System.out.println("===== 连接池就绪 =====");
            System.out.println("连接对象：" + conn.getClass().getName());
            System.out.println("是否自动提交：" + conn.getAutoCommit());
            System.out.println("数据库：" + conn.getMetaData().getDatabaseProductName()
                    + " " + conn.getMetaData().getDatabaseProductVersion());
        } catch (Exception e) {
            System.err.println("❌ 连不上数据库：" + e.getMessage());
            System.err.println();
            System.err.println("排查顺序：");
            System.err.println("  1. MySQL 服务有没有起（服务名一般是 MySQL80）");
            System.err.println("  2. demo_week3 库建了吗（跑 sql/01_init.sql）");
            System.err.println("  3. druid.properties 里 password 改了吗");
            System.err.println("  4. 端口 3306 对不对");
            return;
        }

        try {
            // ---------- 1. 查询全部 ----------
            System.out.println("\n===== 1. 查询全部（SELECT）=====");
            List<Doctor> all = dao.findAll();
            System.out.println("共 " + all.size() + " 条：");
            all.forEach(d -> System.out.println("  " + d));

            // ---------- 2. 新增 ----------
            System.out.println("\n===== 2. 新增（INSERT）=====");
            Doctor newDoctor = new Doctor("周雅琴", "仁和中医医院", "副主任医师",
                    "针灸科", "13800008899", 560);
            Long newId = dao.insert(newDoctor);
            System.out.println("新增成功，数据库生成的自增 id = " + newId);
            System.out.println("对象里的 id 也被回填了：" + newDoctor.getId());

            // ---------- 3. 按 id 查 ----------
            System.out.println("\n===== 3. 按 id 查（SELECT ... WHERE id = ?）=====");
            Optional<Doctor> found = dao.findById(newId);
            System.out.println(found.map(d -> "查到：" + d).orElse("没查到"));
            // 查一个不存在的 id，验证 Optional 是 empty 而不是 null
            System.out.println("查 id=99999：" + dao.findById(99999L).orElse(null));

            // ---------- 4. 修改 ----------
            System.out.println("\n===== 4. 修改（UPDATE）=====");
            newDoctor.setTitle("主任医师");
            newDoctor.setConsultCount(620);
            int updated = dao.update(newDoctor);
            System.out.println("影响行数：" + updated);
            dao.findById(newId).ifPresent(d -> System.out.println("修改后：" + d));

            // ---------- 5. 单字段累加（并发安全的写法）----------
            System.out.println("\n===== 5. 接诊量 +1（UPDATE ... SET x = x + ?）=====");
            dao.increaseConsultCount(newId, 1);
            dao.increaseConsultCount(newId, 1);
            dao.findById(newId).ifPresent(d ->
                    System.out.println("累加两次后：" + d.getConsultCount() + "（应该是 622）"));

            // ---------- 6. 按条件查 ----------
            System.out.println("\n===== 6. 按医院查（WHERE hospital = ?）=====");
            List<Doctor> centerHospital = dao.findByHospital("市中心医院");
            System.out.println("市中心医院 " + centerHospital.size() + " 人：");
            centerHospital.forEach(d -> System.out.println("  " + d));

            // ---------- 7. 批量插入 ----------
            System.out.println("\n===== 7. 批量插入（addBatch + executeBatch）=====");
            List<Doctor> batch = Arrays.asList(
                    new Doctor("孙立群", "市第二人民医院", "主治医师", "骨科", "13800008811", 180),
                    new Doctor("吴海涛", "市第二人民医院", "主任医师", "骨科", "13800008812", 1050),
                    new Doctor("郑晓丹", "市第二人民医院", "副主任医师", "儿科", "13800008813", 480));
            int inserted = dao.insertBatch(batch);
            System.out.println("批量插入 " + inserted + " 条，当前总数：" + dao.count());

            // ---------- 8. 查出来的结果直接喂给 Stream ----------
            System.out.println("\n===== 8. JDBC 查询结果 + Stream 加工 =====");
            List<Doctor> afterBatch = dao.findAll();

            // 按医院统计人数
            Map<String, Long> countByHospital = afterBatch.stream()
                    .collect(Collectors.groupingBy(Doctor::getHospital, Collectors.counting()));
            System.out.println("各医院人数：" + countByHospital);

            // 接诊量 TOP3
            List<String> top3 = afterBatch.stream()
                    .sorted(Comparator.comparing(Doctor::getConsultCount).reversed())
                    .limit(3)
                    .map(d -> d.getName() + "(" + d.getConsultCount() + ")")
                    .collect(Collectors.toList());
            System.out.println("接诊量 TOP3：" + top3);

            // 平均接诊量
            double avg = afterBatch.stream()
                    .mapToInt(Doctor::getConsultCount)
                    .average()
                    .orElse(0);
            System.out.printf("平均接诊量：%.1f%n", avg);

            // ⚠️ 这里体现了一个重要认知：
            //    「查数据」用 JDBC/SQL，「算数据」用 Stream。
            //    不要在 SQL 里写一堆 GROUP BY 然后又在 Java 里再算一遍，
            //    也不要查全表到内存里再 filter——大表会 OOM。
            //    正确分工：数据库做筛选和聚合（能走索引），Java 做格式化和业务组装。

            // ---------- 9. 删除 ----------
            System.out.println("\n===== 9. 删除（DELETE）=====");
            int deleted = dao.deleteById(newId);
            System.out.println("删除 id=" + newId + "，影响行数：" + deleted);
            System.out.println("删除后总数：" + dao.count() + "（回到 " + all.size() + " + 3 条批量）");

            // 清理批量插入的数据，让脚本可以反复跑
            for (Doctor d : batch) {
                // 按手机号定位（批量插入没回填 id）
                afterBatch.stream()
                        .filter(x -> x.getPhone().equals(d.getPhone()))
                        .findFirst()
                        .ifPresent(x -> {
                            try {
                                dao.deleteById(x.getId());
                            } catch (SQLException e) {
                                System.err.println("清理失败：" + e.getMessage());
                            }
                        });
            }
            System.out.println("清理完毕，最终总数：" + dao.count());

        } catch (SQLException e) {
            System.err.println("❌ SQL 执行失败：" + e.getMessage());
            System.err.println("SQLState: " + e.getSQLState() + " / ErrorCode: " + e.getErrorCode());
            System.err.println();
            System.err.println("常见错误码：");
            System.err.println("  1045 → 用户名或密码错");
            System.err.println("  1049 → 数据库不存在（没跑 01_init.sql）");
            System.err.println("  1146 → 表不存在");
            System.err.println("  1062 → 唯一键冲突（手机号重复）");
            e.printStackTrace();
        }
    }
}
