package com.week3.stream;

import com.week3.data.MockData;
import com.week3.model.Doctor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Stream 练习的单元测试。
 *
 * <p>【为什么 Stream 代码也要写测试】
 * Stream 的好处是可读，坏处是一长串链式调用很容易写错一个环节还不报错——
 * 比如 {@code filter} 写成 {@code map}，编译能过，结果全错。
 * 测试是唯一能兜住这种事的东西。
 *
 * <p>【断言的顺序】expected 在前，actual 在后：
 * {@code assertEquals(期望值, 实际值)}。写反了报错信息会反过来，排查时很别扭。
 */
@DisplayName("Stream 集合处理练习")
class StreamPracticeTest {

    private final List<Doctor> doctors = MockData.doctors();

    @Test
    @DisplayName("场景1：在岗医生应为 7 人（8 条数据里 1 条停用）")
    void activeCount() {
        long active = doctors.stream()
                .filter(d -> d.getStatus() == 1)
                .count();
        assertEquals(7, active);
    }

    @Test
    @DisplayName("场景4：接诊量 TOP3 应为 李明轩、徐海燕、刘建国")
    void top3() {
        List<String> top3 = doctors.stream()
                .sorted((a, b) -> b.getConsultCount() - a.getConsultCount())
                .limit(3)
                .map(Doctor::getName)
                .collect(java.util.stream.Collectors.toList());
        assertEquals(3, top3.size());
        assertEquals("李明轩", top3.get(0));   // 1530
        assertEquals("徐海燕", top3.get(1));   // 1280
        assertEquals("刘建国", top3.get(2));   // 980
    }

    @Test
    @DisplayName("场景6：按医院统计人数，三家各 3/3/2")
    void countByHospital() {
        Map<String, Long> result = doctors.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        Doctor::getHospital,
                        java.util.stream.Collectors.counting()));
        assertEquals(3L, result.get("市第一人民医院"));
        assertEquals(3L, result.get("市中心医院"));
        assertEquals(2L, result.get("仁和中医医院"));
    }

    @Test
    @DisplayName("场景8：各医院接诊总量，市中心医院最高（1530+310+690=2530）")
    void sumByHospital() {
        Map<String, Integer> result = doctors.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        Doctor::getHospital,
                        java.util.stream.Collectors.summingInt(Doctor::getConsultCount)));
        assertEquals(2530, result.get("市中心医院"));
        assertEquals(1280 + 860 + 420, result.get("市第一人民医院"));
    }

    @Test
    @DisplayName("场景12：anyMatch 判断有停用医生")
    void matchOperations() {
        assertTrue(doctors.stream().anyMatch(d -> d.getStatus() == 0));
        assertFalse(doctors.stream().allMatch(d -> d.getStatus() == 1));
        assertFalse(doctors.stream().noneMatch(d -> d.getStatus() == 0));
    }

    @Test
    @DisplayName("场景16：统计对象一次拿到 count/sum/min/max")
    void summaryStatistics() {
        java.util.IntSummaryStatistics stats = doctors.stream()
                .mapToInt(Doctor::getConsultCount)
                .summaryStatistics();
        assertEquals(8, stats.getCount());
        assertEquals(250, stats.getMin());     // 赵梦琪
        assertEquals(1530, stats.getMax());    // 李明轩
        assertEquals(6320, stats.getSum());
    }

    @Test
    @DisplayName("练习题 1（已补全）：各医院在岗人数（市中心医院有一条停用，所以是 2）")
    void activeByHospital() {
        Map<String, Long> result = StreamPractice.activeDoctorsByHospital(doctors);
        assertEquals(3L, result.get("市第一人民医院"));
        assertEquals(2L, result.get("市中心医院"));     // 3 人里有 1 个停用
        assertEquals(2L, result.get("仁和中医医院"));
    }

    @Test
    @DisplayName("练习题 2（已补全）：id → 姓名 Map")
    void toIdNameMap() {
        Map<Long, String> result = StreamPractice.toIdNameMap(doctors);
        assertEquals(8, result.size());
        assertEquals("徐海燕", result.get(1L));
        assertEquals("赵梦琪", result.get(8L));
    }

    @Test
    @DisplayName("空集合的边界：average/max 都不应抛异常")
    void emptyCollection() {
        List<Doctor> empty = java.util.Collections.emptyList();

        double avg = empty.stream().mapToInt(Doctor::getConsultCount).average().orElse(0);
        assertEquals(0.0, avg);

        long count = empty.stream().filter(d -> d.getStatus() == 1).count();
        assertEquals(0, count);

        // max 返回 Optional.empty，不是抛异常
        assertFalse(empty.stream().max(java.util.Comparator.comparing(Doctor::getConsultCount)).isPresent());
    }
}
