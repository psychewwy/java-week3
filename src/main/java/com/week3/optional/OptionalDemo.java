package com.week3.optional;

import com.week3.data.MockData;
import com.week3.model.Doctor;

import java.util.List;
import java.util.Optional;

/**
 * Optional：把「可能没有值」这件事写进类型里。
 *
 * <p>【它解决什么问题】
 * {@code null} 是 Java 最著名的设计失误（Tony Hoare 自己称之为「十亿美元的错误」）：
 * 方法返回 null 时，调用方根本不知道要不要判空，忘了判空就是 NullPointerException。
 * Optional 是**编译器能看见的「这里可能是空的」标记**。
 *
 * <p>【前端对照】
 * TS 里用 {@code Doctor | undefined} 表达「可能没有」，用 {@code ?.} 安全访问。
 * Java 没有 {@code ?.}，用 Optional 的链式方法代替：
 * <pre>
 * TS ：doctor?.getName() ?? "未知"
 * Java：optional.map(Doctor::getName).orElse("未知")
 * </pre>
 *
 * <p>【一句话用法】**不要在字段和参数上用 Optional，只在返回值上用。**
 * 它是个「返回值包装器」，不是「万能空值工具」。
 */
public class OptionalDemo {

    public static void main(String[] args) {
        List<Doctor> doctors = MockData.doctors();

        // ================================================================
        // 一、三种创建方式
        // ================================================================
        System.out.println("===== 一、创建 =====");

        // ① of：确定不为 null 时用。传 null 会立刻抛 NPE（这是故意的，早失败早发现）
        Optional<String> sure = Optional.of("确定有值");

        // ② ofNullable：可能为 null 时用（99% 的场景都该用它）
        //    ⚠️ 注意：findById 已经返回 Optional 了，不需要再套 ofNullable，
        //       套了会变成 Optional<Optional<Doctor>>，get() 出来还是 Optional，编译直接报错。
        //       这里用一个可能为 null 的变量演示 ofNullable 的原始用途。
        Doctor mayBeNull = null;
        Optional<Doctor> maybe = Optional.ofNullable(mayBeNull);

        // ③ empty：明确表示「就是没有」
        Optional<String> none = Optional.empty();

        System.out.println("of        ：" + sure.get());
        System.out.println("ofNullable：" + maybe);   // Optional.empty
        System.out.println("empty     ：" + none);

        // ================================================================
        // 二、取值：orElse 家族（四个必须分清）
        // ================================================================
        System.out.println("\n===== 二、orElse 家族 =====");

        Optional<Doctor> found = findById(doctors, 1L);
        Optional<Doctor> missing = findById(doctors, 999L);

        // ① orElse：没有就用默认值。⚠️ 注意——默认值**无论如何都会被创建**
        Doctor d1 = missing.orElse(new Doctor("兜底医生", "-", "-", "-", "-", 0));
        System.out.println("orElse        ：" + d1.getName() + "（兜底对象被 new 出来了）");

        // ② orElseGet：没有才执行 Supplier，有值就不执行
        //    区别在性能：orElse 的参数是「先算好再传」，orElseGet 是「要用才算」
        Doctor d2 = found.orElseGet(() -> new Doctor("兜底医生", "-", "-", "-", "-", 0));
        System.out.println("orElseGet     ：" + d2.getName() + "（有值，Supplier 没执行）");

        // ③ orElseThrow：没有就抛异常（业务里最常用）
        try {
            missing.orElseThrow(() -> new IllegalStateException("医生不存在，id=999"));
        } catch (IllegalStateException e) {
            System.out.println("orElseThrow   ：" + e.getMessage());
        }

        // ④ get()：不推荐裸调！没有值时抛 NoSuchElementException，和 NPE 一样难查
        //    唯一合理场景：你已经 isPresent() 判断过了
        if (found.isPresent()) {
            System.out.println("get()         ：" + found.get().getName() + "（判过 isPresent 才安全）");
        }

        // Java 9+ 有 or()，Java 8 没有。公司用 Java 8 就别写。

        // ================================================================
        // 三、链式处理：map / flatMap / filter
        // ================================================================
        System.out.println("\n===== 三、链式处理 =====");

        // map：有值就转换，没值继续是 empty（不会抛异常，这是它比 null 链安全的地方）
        String name = findById(doctors, 4L)
                .map(Doctor::getName)
                .orElse("未知医生");
        System.out.println("map           ：id=4 → " + name);

        String missingName = findById(doctors, 999L)
                .map(Doctor::getName)
                .orElse("未知医生");
        System.out.println("map           ：id=999 → " + missingName + "（不会 NPE）");

        // filter：条件不满足也变 empty
        String bigHospital = findById(doctors, 7L)
                .filter(d -> "市中心医院".equals(d.getHospital()))
                .map(Doctor::getName)
                .orElse("不属于市中心医院");
        System.out.println("filter        ：id=7 → " + bigHospital);

        // ifPresent / ifPresentOrElse（后者是 Java 9，Java 8 只有 ifPresent）
        findById(doctors, 2L)
                .ifPresent(d -> System.out.println("ifPresent     ：找到了 " + d.getName()
                        + "，接诊量 " + d.getConsultCount()));

        // ================================================================
        // 四、真实业务里的典型用法
        // ================================================================
        System.out.println("\n===== 四、业务用法 =====");

        // 场景：查医生详情，查不到抛业务异常
        Doctor detail = findById(doctors, 4L)
                .orElseThrow(() -> new IllegalArgumentException("医生不存在"));
        System.out.println("查详情        ：" + detail.getName() + " / " + detail.getHospital());

        // 场景：取最大接诊量，集合为空时给 0
        int maxCount = doctors.stream()
                .map(Doctor::getConsultCount)
                .max(Integer::compareTo)
                .orElse(0);
        System.out.println("求最大值      ：" + maxCount + "（空集合时给 0，不会抛异常）");

        // 场景：嵌套取值（订单 → 用户 → 手机号），任一层为空都不会炸
        System.out.println("嵌套取值      ：" + getPhoneSafely(doctors, 3L));

        // ================================================================
        // 五、三个必须避开的坑
        // ================================================================
        System.out.println("\n===== 五、三个坑 =====");

        System.out.println("坑1：Optional.of(null) 直接抛 NPE，可能为空就用 ofNullable");
        System.out.println("坑2：不要把 Optional 当字段/参数类型，它只该做返回值（序列化也会出问题）");
        System.out.println("坑3：orElse(new Xxx()) 每次都会 new，性能敏感处用 orElseGet(() -> new Xxx())");
        System.out.println("坑4：isPresent() + get() 等于换个写法的判空，没体现 Optional 的价值");
        System.out.println("      → 应该 map/orElse/orElseThrow 链式处理");
    }

    /** 按 id 查医生，返回 Optional 而不是可能为 null 的 Doctor */
    static Optional<Doctor> findById(List<Doctor> list, Long id) {
        return list.stream()
                .filter(d -> d.getId().equals(id))
                .findFirst();          // findFirst 本身就返回 Optional
    }

    /** 安全取手机号：中间任何一环为空，最终返回空串而不是抛 NPE */
    static String getPhoneSafely(List<Doctor> list, Long id) {
        return findById(list, id)
                .map(Doctor::getPhone)
                .map(p -> p.substring(0, 3) + "****" + p.substring(7))
                .orElse("");
    }
}
