package com.week3.stream;

import com.week3.data.MockData;
import com.week3.model.Doctor;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Stream 全套操作演示。
 *
 * <p>【Stream 是什么】它不是集合，是「对集合元素做流水线加工」的工具。
 * 数据不存进 Stream，只流过一次，用完就废（所以同一个 Stream 不能消费两次）。
 *
 * <p>【三个阶段，缺一不可】
 * <pre>
 * 数据源           中间操作（惰性，可以串 N 个）              终止操作（触发执行）
 * list.stream() → .filter().map().sorted().limit() → .collect() / .forEach() / .count()
 * </pre>
 * ⚠️ **没有终止操作，中间操作一行都不会执行**。这是新手最常见的误解——
 * 写了一大串 filter/map，结果什么都没发生，因为没写 collect。
 *
 * <p>【和 for 循环怎么选】
 * <table border="1">
 *   <tr><th>场景</th><th>用哪个</th></tr>
 *   <tr><td>简单遍历、需要 break/continue、需要下标</td><td>for 循环</td></tr>
 *   <tr><td>筛选、转换、分组、统计、排序组合</td><td>Stream（可读性好得多）</td></tr>
 *   <tr><td>性能敏感的热点代码</td><td>for 循环（Stream 有装箱和 lambda 调用开销）</td></tr>
 * </table>
 */
public class StreamDemo {

    public static void main(String[] args) {

        List<Doctor> doctors = MockData.doctors();

        // ================================================================
        // 一、创建 Stream 的三种方式
        // ================================================================
        System.out.println("===== 一、创建 =====");

        Stream<String> s1 = Arrays.asList("a", "b", "c").stream();   // ① 集合
        Stream<String> s2 = Stream.of("a", "b", "c");                // ② 直接给元素
        Stream<String> s3 = Arrays.stream(new String[]{"a", "b", "c"}); // ③ 数组
        System.out.println("三种方式的元素个数：" + s1.count() + s2.count() + s3.count());

        // ================================================================
        // 二、中间操作（返回新 Stream，可以无限串联）
        // ================================================================

        System.out.println("\n===== 二、中间操作 =====");

        // ① filter：按条件筛选（对应 SQL 的 WHERE）
        long activeCount = doctors.stream()
                .filter(d -> d.getStatus() == 1)
                .count();
        System.out.println("① filter   在岗医生数：" + activeCount);

        // ② map：一个元素变成一个元素（对应 SQL 的 SELECT 某列）
        List<String> names = doctors.stream()
                .map(Doctor::getName)
                .collect(Collectors.toList());
        System.out.println("② map      所有姓名：" + names);

        // ③ sorted：排序。不传参数要求元素实现 Comparable；传 Comparator 更灵活
        List<String> sortedNames = doctors.stream()
                .sorted((a, b) -> b.getConsultCount() - a.getConsultCount())   // 接诊量降序
                .map(Doctor::getName)
                .collect(Collectors.toList());
        System.out.println("③ sorted   按接诊量降序：" + sortedNames);

        // ④ distinct：去重（依赖 equals/hashCode，实体类不重写这俩方法去重会失效）
        List<String> hospitals = doctors.stream()
                .map(Doctor::getHospital)
                .distinct()
                .collect(Collectors.toList());
        System.out.println("④ distinct 医院列表：" + hospitals);

        // ⑤ limit / skip：分页的底层
        List<String> page2 = doctors.stream()
                .sorted((a, b) -> b.getConsultCount() - a.getConsultCount())
                .skip(2)      // 跳过前 2 条
                .limit(3)     // 取 3 条
                .map(Doctor::getName)
                .collect(Collectors.toList());
        System.out.println("⑤ limit    接诊量第 3~5 名：" + page2);

        // ⑥ flatMap：一个元素变成多个元素（把「嵌套集合」拍平）
        List<List<String>> nested = Arrays.asList(
                Arrays.asList("内科", "外科"),
                Arrays.asList("儿科", "妇科"));
        List<String> flat = nested.stream()
                .flatMap(List::stream)      // 把每个小 List 摊开
                .collect(Collectors.toList());
        System.out.println("⑥ flatMap  拍平嵌套集合：" + flat);

        // ⑦ peek：中间环节看一眼（调试用，别用来改数据）
        System.out.print("⑦ peek     调试输出：");
        doctors.stream()
                .filter(d -> d.getStatus() == 0)
                .peek(d -> System.out.print(d.getName() + " "))
                .collect(Collectors.toList());
        System.out.println();

        // ================================================================
        // 三、终止操作（触发执行，返回结果或副作用）
        // ================================================================

        System.out.println("\n===== 三、终止操作 =====");

        // ① collect：收集成集合/Map/字符串（最常用）
        System.out.println("① collect  toList：" + names.size() + " 条");

        // ② 求平均 / 求和 / 统计
        double avg = doctors.stream()
                .mapToInt(Doctor::getConsultCount)      // 转成 IntStream，避免装箱
                .average()
                .orElse(0);
        System.out.printf("② average  平均接诊量：%.1f%n", avg);

        int total = doctors.stream().mapToInt(Doctor::getConsultCount).sum();
        System.out.println("② sum      总接诊量：" + total);

        // ③ max / min：返回 Optional，因为空集合没有最大值
        Optional<Doctor> top = doctors.stream()
                .max((a, b) -> a.getConsultCount() - b.getConsultCount());
        System.out.println("③ max      接诊量最高的：" + top.map(Doctor::getName).orElse("无"));

        // ④ anyMatch / allMatch / noneMatch：布尔判断，短路执行
        boolean anyStopped = doctors.stream().anyMatch(d -> d.getStatus() == 0);
        boolean allActive = doctors.stream().allMatch(d -> d.getStatus() == 1);
        System.out.println("④ anyMatch 有停用的吗：" + anyStopped
                + " / allMatch 全在岗吗：" + allActive);

        // ⑤ findFirst：找第一个，返回 Optional
        Optional<Doctor> first = doctors.stream()
                .filter(Doctor::isHighVolume)
                .findFirst();
        System.out.println("⑤ findFirst 第一个高接诊量医生："
                + first.map(Doctor::getName).orElse("无"));

        // ⑥ reduce：把元素合并成一个值（求和/求最大值都用它，sum/max 是它的特化）
        Optional<Integer> reduced = doctors.stream()
                .map(Doctor::getConsultCount)
                .reduce((a, b) -> a + b);
        System.out.println("⑥ reduce   累加结果：" + reduced.orElse(0));

        // ⑦ groupingBy：分组，返回 Map
        Map<String, List<Doctor>> byHospital = doctors.stream()
                .collect(Collectors.groupingBy(Doctor::getHospital));
        System.out.println("⑦ groupingBy 分组结果：");
        byHospital.forEach((h, list) ->
                System.out.println("     " + h + " → " + list.size() + " 人：" 
                        + list.stream().map(Doctor::getName).collect(Collectors.toList())));

        // ⑧ joining：拼成字符串（比 StringBuilder 循环简洁）
        String joined = doctors.stream()
                .map(Doctor::getName)
                .collect(Collectors.joining("、", "【", "】"));
        System.out.println("⑧ joining  拼接：" + joined);

        // ================================================================
        // 四、两个必须知道的坑
        // ================================================================

        System.out.println("\n===== 四、两个坑 =====");

        // 坑 1：惰性求值 —— 不写终止操作，前面全部不执行
        System.out.println("坑1：下面这行 filter 没有任何输出，因为没有终止操作");
        doctors.stream().filter(d -> {
            System.out.println("     （这行永远不会打印）" + d.getName());
            return true;
        });

        // 坑 2：Stream 不能重复消费
        // Stream<String> once = Stream.of("a", "b");
        // once.count();
        // once.count();     // ❌ IllegalStateException: stream has already been operated upon or closed
        System.out.println("坑2：同一个 Stream 只能消费一次，第二次抛 IllegalStateException");

        // 补充：并行流 parallelStream() 不要随便用
        // 数据量小（< 1 万）用并行反而更慢，因为有线程拆分和合并的开销；
        // 而且 parallelStream 默认用 ForkJoinPool.commonPool，会和其他并行任务抢线程。
        System.out.println("补充：parallelStream() 只在数据量大 + 计算密集时才划算");

        // IntStream.range 是替代 for-i 的常见写法
        System.out.println("\nIntStream.range(1,4) 生成：" 
                + IntStream.range(1, 4).boxed().collect(Collectors.toList()));
    }
}
