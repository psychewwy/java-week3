package com.week3.stream;

import com.week3.data.MockData;
import com.week3.model.Doctor;

import java.util.Comparator;
import java.util.IntSummaryStatistics;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * 【考核项 1】用 Stream 完成一组集合处理练习。
 *
 * <p>这 15 个场景全部来自真实业务：医生列表页、分组统计报表、导出 Excel、分页查询。
 * 每一个都是「不用 Stream 就要写 15 行 for 循环」的典型场景。
 *
 * <p>【跑法】
 * <pre>
 * mvn exec:java -Dexec.mainClass=com.week3.stream.StreamPractice
 * </pre>
 *
 * <p>【数据】8 位医生，来自 {@link MockData}，和 sql/01_init.sql 一致。
 */
public class StreamPractice {

    public static void main(String[] args) {
        List<Doctor> doctors = MockData.doctors();

        System.out.println("原始数据（8 条）：");
        doctors.forEach(d -> System.out.println("  " + d));

        // ============================================================
        // 场景 1：筛出在岗医生（WHERE status = 1）
        // ============================================================
        List<Doctor> active = doctors.stream()
                .filter(d -> d.getStatus() == 1)
                .collect(Collectors.toList());
        System.out.println("\n[01] 在岗医生 " + active.size() + " 人："
                + active.stream().map(Doctor::getName).collect(Collectors.toList()));
        // ⚠️ getStatus() 返回 Integer，用 == 1 比较会触发自动拆箱；
        //    如果 status 是 null 就 NPE。严谨写法：Integer.valueOf(1).equals(d.getStatus())

        // ============================================================
        // 场景 2：只取姓名列（SELECT name）
        // ============================================================
        List<String> names = doctors.stream()
                .map(Doctor::getName)
                .collect(Collectors.toList());
        System.out.println("[02] 所有姓名：" + names);

        // ============================================================
        // 场景 3：按接诊量降序排序（ORDER BY consult_count DESC）
        // ============================================================
        List<Doctor> byCountDesc = doctors.stream()
                .sorted(Comparator.comparing(Doctor::getConsultCount).reversed())
                .collect(Collectors.toList());
        System.out.println("[03] 接诊量降序：" + byCountDesc.stream()
                .map(d -> d.getName() + "(" + d.getConsultCount() + ")")
                .collect(Collectors.toList()));
        // 不要写 (a,b) -> b.getConsultCount() - a.getConsultCount()：
        // 差值可能溢出 int。Comparator.comparing().reversed() 是标准写法。

        // ============================================================
        // 场景 4：接诊量 TOP 3（ORDER BY ... LIMIT 3）
        // ============================================================
        List<String> top3 = doctors.stream()
                .sorted(Comparator.comparing(Doctor::getConsultCount).reversed())
                .limit(3)
                .map(Doctor::getName)
                .collect(Collectors.toList());
        System.out.println("[04] 接诊量 TOP3：" + top3);

        // ============================================================
        // 场景 5：按医院分组（GROUP BY hospital）
        // ============================================================
        Map<String, List<Doctor>> byHospital = doctors.stream()
                .collect(Collectors.groupingBy(Doctor::getHospital));
        System.out.println("[05] 按医院分组：");
        byHospital.forEach((h, list) -> System.out.println("     " + h
                + " → " + list.stream().map(Doctor::getName).collect(Collectors.toList())));

        // ============================================================
        // 场景 6：按医院统计人数（SELECT hospital, COUNT(*) GROUP BY hospital）
        // ============================================================
        Map<String, Long> countByHospital = doctors.stream()
                .collect(Collectors.groupingBy(Doctor::getHospital, Collectors.counting()));
        System.out.println("[06] 各医院人数：" + countByHospital);

        // ============================================================
        // 场景 7：按职称统计平均接诊量（GROUP BY title, AVG(consult_count)）
        // ============================================================
        Map<String, Double> avgByTitle = doctors.stream()
                .collect(Collectors.groupingBy(
                        Doctor::getTitle,
                        Collectors.averagingInt(Doctor::getConsultCount)));
        System.out.println("[07] 各职称平均接诊量：");
        avgByTitle.forEach((t, avg) -> System.out.printf("     %-8s %.1f%n", t, avg));

        // ============================================================
        // 场景 8：各医院接诊量总和，并按总量降序（报表页的排行）
        // ============================================================
        Map<String, Integer> sumByHospital = doctors.stream()
                .collect(Collectors.groupingBy(
                        Doctor::getHospital,
                        Collectors.summingInt(Doctor::getConsultCount)));
        // 默认 groupingBy 返回 HashMap，顺序不可控。
        // 要按 value 排序，只能先排好再放进 LinkedHashMap 保留顺序
        Map<String, Integer> sortedBySum = sumByHospital.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new));
        System.out.println("[08] 各医院接诊总量（降序）：" + sortedBySum);

        // ============================================================
        // 场景 9：接诊量超过 800 的医生姓名（先过滤再取列）
        // ============================================================
        List<String> highVolumeNames = doctors.stream()
                .filter(Doctor::isHighVolume)      // 方法引用，等价 d -> d.isHighVolume()
                .map(Doctor::getName)
                .collect(Collectors.toList());
        System.out.println("[09] 高接诊量(>800)：" + highVolumeNames);

        // ============================================================
        // 场景 10：各科室人数，按人数降序（TreeMap 保证 key 有序 / 排序后收集）
        // ============================================================
        Map<String, Long> deptCount = doctors.stream()
                .collect(Collectors.groupingBy(
                        Doctor::getDepartment,
                        TreeMap::new,                  // 指定 Map 实现，key 自然排序
                        Collectors.counting()));
        System.out.println("[10] 各科室人数（科室名有序）：" + deptCount);

        // ============================================================
        // 场景 11：拼成一行报表字符串（导出 Excel 的标题行常用）
        // ============================================================
        String report = doctors.stream()
                .filter(d -> d.getStatus() == 1)
                .map(d -> d.getName() + "-" + d.getHospital())
                .collect(Collectors.joining(" | ", "[", "]"));
        System.out.println("[11] 报表拼接：" + report);

        // ============================================================
        // 场景 12：布尔判断（前端置灰按钮用）
        // ============================================================
        boolean hasStopped = doctors.stream().anyMatch(d -> d.getStatus() == 0);
        boolean allActive = doctors.stream().allMatch(d -> d.getStatus() == 1);
        boolean noStopped = doctors.stream().noneMatch(d -> d.getStatus() == 0);
        System.out.println("[12] 有停用：" + hasStopped
                + " / 全在岗：" + allActive
                + " / 无停用：" + noStopped);
        // anyMatch / allMatch / noneMatch 都是「短路」的：
        // 找到第一个满足条件的就停，不会遍历完整个集合。

        // ============================================================
        // 场景 13：分页（第 2 页，每页 3 条）
        // ============================================================
        int pageNo = 2, pageSize = 3;
        List<String> page2 = doctors.stream()
                .sorted(Comparator.comparing(Doctor::getId))
                .skip((long) (pageNo - 1) * pageSize)   // 跳过 (2-1)*3 = 3 条
                .limit(pageSize)
                .map(Doctor::getName)
                .collect(Collectors.toList());
        System.out.println("[13] 第 " + pageNo + " 页（每页 " + pageSize + " 条）：" + page2);

        // ============================================================
        // 场景 14：手机号脱敏列表（合规要求，导出时必做）
        // ============================================================
        List<String> maskedPhones = doctors.stream()
                .map(Doctor::getPhone)
                .map(p -> p.substring(0, 3) + "****" + p.substring(7))
                .collect(Collectors.toList());
        System.out.println("[14] 脱敏后：" + maskedPhones);

        // ============================================================
        // 场景 15：二级分组（医院 → 职称 → 医生列表）
        // ============================================================
        Map<String, Map<String, List<String>>> twoLevel = doctors.stream()
                .collect(Collectors.groupingBy(
                        Doctor::getHospital,
                        Collectors.groupingBy(
                                Doctor::getTitle,
                                Collectors.mapping(Doctor::getName, Collectors.toList()))));
        System.out.println("[15] 二级分组：");
        twoLevel.forEach((hospital, titleMap) -> {
            System.out.println("     " + hospital);
            titleMap.forEach((title, list) ->
                    System.out.println("       " + title + " → " + list));
        });

        // ============================================================
        // 场景 16：一次拿到 count/sum/min/max/avg（统计卡片）
        // ============================================================
        IntSummaryStatistics stats = doctors.stream()
                .mapToInt(Doctor::getConsultCount)
                .summaryStatistics();
        System.out.println("[16] 接诊量统计：" + stats);
        System.out.printf("     count=%d sum=%d min=%d max=%d avg=%.1f%n",
                stats.getCount(), stats.getSum(), stats.getMin(), stats.getMax(), stats.getAverage());
        // 这个类特别好用：前端仪表盘那 5 个数字，一次遍历全拿到，
        // 不用写 memory/avg/min/max 四遍 stream。

        // ============================================================
        // 场景 17：找接诊量最高的医生（Optional 处理空集合）
        // ============================================================
        Optional<Doctor> busiest = doctors.stream()
                .max(Comparator.comparing(Doctor::getConsultCount));
        System.out.println("[17] 最忙的医生：" + busiest
                .map(d -> d.getName() + "（" + d.getConsultCount() + " 次）")
                .orElse("无数据"));

        // ============================================================
        // 场景 18：按「同名」分组计数（找出重名医生）
        // ============================================================
        Map<String, Long> nameCount = doctors.stream()
                .collect(Collectors.groupingBy(Doctor::getName, Collectors.counting()));
        List<String> duplicates = nameCount.entrySet().stream()
                .filter(e -> e.getValue() > 1)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
        System.out.println("[18] 重名医生：" + (duplicates.isEmpty() ? "无" : duplicates));

        // ============================================================
        // 场景 19（练习题 1，已补全）：统计「每家医院的在岗医生数」，只算 status=1
        // ============================================================
        // 提示：先 filter 再 groupingBy，或者 groupingBy 后对每组 filter 再 count
        // 目标输出形如：{市第一人民医院=3, 市中心医院=2, 仁和中医医院=2}
        Map<String, Long> activeByHospital = activeDoctorsByHospital(doctors);
        System.out.println("[19] 各医院在岗人数：" + activeByHospital);

        // ============================================================
        // 场景 20（练习题 2，已补全）：把医生列表转成 Map<id, name>
        // ============================================================
        // 提示：Collectors.toMap(Doctor::getId, Doctor::getName)
        //       ⚠️ toMap 遇到重复 key 会抛 IllegalStateException，要传第三个参数决定保留谁
        Map<Long, String> idNameMap = toIdNameMap(doctors);
        System.out.println("[20] id → 姓名：" + idNameMap);
    }

    // ================================================================
    // 下面是两个 Stream 练习题的参考答案，均已补全并通过单元测试。
    // 自己练习时，可以先删除方法体，再按照注释中的思路重新实现。
    // ================================================================

    /**
     * 【练习题 1｜已补全】统计每家医院的在岗医生数。
     *
     * <pre>
     * 思路：doctors.stream()
     *           .filter(d -&gt; d.getStatus() == 1)          // 先筛在岗
     *           .collect(Collectors.groupingBy(
     *                   Doctor::getHospital,
     *                   Collectors.counting()));          // 再按医院计数
     * </pre>
     */
    static Map<String, Long> activeDoctorsByHospital(List<Doctor> doctors) {
        return doctors.stream()
                .filter(d -> d.getStatus() != null && d.getStatus() == 1)
                .collect(Collectors.groupingBy(Doctor::getHospital, Collectors.counting()));
    }

    /**
     * 【练习题 2｜已补全】把医生列表转成 id → 姓名 的 Map。
     *
     * <pre>
     * 思路：Collectors.toMap(Doctor::getId, Doctor::getName)
     * 坑：toMap 的 key 重复会抛 IllegalStateException，
     *     必须传第三个参数 (a, b) -&gt; a 决定保留哪一个。
     * </pre>
     */
    static Map<Long, String> toIdNameMap(List<Doctor> doctors) {
        return doctors.stream()
                .collect(Collectors.toMap(
                        Doctor::getId,
                        Doctor::getName,
                        (existing, replacement) -> existing));   // 重复时保留先出现的
    }
}
