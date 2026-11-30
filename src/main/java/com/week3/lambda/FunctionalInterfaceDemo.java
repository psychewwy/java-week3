package com.week3.lambda;

import com.week3.model.Doctor;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * 函数式接口：Lambda 的「类型」。
 *
 * <p>【一句话理解】Lambda 不是「匿名内部类的简写」，它是**函数式接口的实例**。
 * 一个接口里只有一个抽象方法（SAM，Single Abstract Method），编译器就允许你用 Lambda 写它。
 *
 * <p>【前端对照】
 * <pre>
 * TS：type Handler = (x: number) => number
 *     const double: Handler = x => x * 2
 *
 * Java：interface Handler { int apply(int x); }
 *       Handler doubleIt = x -> x * 2;
 * </pre>
 * 区别：TS 的 type 只做类型检查；Java 的接口是真实类型，还能用 {@code @FunctionalInterface} 约束。
 */
public class FunctionalInterfaceDemo {

    // ================================================================
    // 一、自定义函数式接口
    // ================================================================

    /**
     * 【@FunctionalInterface】不是必须的，但强烈建议加。
     * 加上后编译器会检查：这个接口只能有一个抽象方法。
     * 哪天别人手滑加了第二个方法，编译立刻报错，而不是等到调用方莫名其妙失败。
     */
    @FunctionalInterface
    interface PriceCalculator {
        /** 只有一个抽象方法 → 可以用 Lambda 实现 */
        double calculate(double originPrice, int count);
    }

    // ================================================================
    // 二、JDK 自带的四大函数式接口（记住这四个，90% 场景够用）
    // ================================================================
    //
    //   Predicate<T>      T      → boolean    判断/过滤      前端 (x) => boolean
    //   Function<T,R>     T      → R          转换/映射      前端 (x) => y
    //   Consumer<T>       T      → void       消费/遍历      前端 (x) => { ... }
    //   Supplier<T>       ()     → T          生产/提供      前端 () => x
    //
    // 记忆方法：Predicate 判、Function 转、Consumer 吃、Supplier 供。

    public static void main(String[] args) {

        // ---------- 自定义接口用 Lambda 实现 ----------
        // 参数类型可以省略（编译器从接口签名推断），参数名随意
        PriceCalculator vipPrice = (price, count) -> price * count * 0.8;
        PriceCalculator normalPrice = (price, count) -> price * count;

        System.out.println("===== 自定义函数式接口 =====");
        System.out.printf("VIP   ：100 元 × 3 次 = %.2f%n", vipPrice.calculate(100, 3));
        System.out.printf("普通  ：100 元 × 3 次 = %.2f%n", normalPrice.calculate(100, 3));

        System.out.println("\n===== 四大内置接口 =====");

        // ---------- ① Predicate<T>：判断 ----------
        // 抽象方法：boolean test(T t)
        Predicate<String> isPhone = s -> s != null && s.matches("1[3-9]\\d{9}");
        System.out.println("predicate : 13800008801 是手机号？" + isPhone.test("13800008801"));
        System.out.println("predicate : 12345 是手机号？" + isPhone.test("12345"));

        // Predicate 支持逻辑组合：and / or / negate，对应 && / || / !
        Predicate<String> notEmpty = s -> s != null && !s.isEmpty();
        Predicate<String> validPhone = isPhone.and(notEmpty);
        System.out.println("predicate : and 组合后 13800008801 → " + validPhone.test("13800008801"));

        // ---------- ② Function<T,R>：转换 ----------
        // 抽象方法：R apply(T t)
        Function<Doctor, String> nameOf = d -> d.getName();
        Function<String, String> maskPhone = p -> p.substring(0, 3) + "****" + p.substring(7);

        Doctor d1 = new Doctor("徐海燕", "市第一人民医院", "主任医师",
                "心血管内科", "13800008801", 1280);
        d1.setId(1L);

        // andThen：先转一次再转一次，形成管道
        Function<Doctor, String> nameWithSuffix = nameOf.andThen(n -> n + " 医生");

        System.out.println("function  : 取名字 → " + nameOf.apply(d1));
        System.out.println("function  : andThen 串起来 → " + nameWithSuffix.apply(d1));
        System.out.println("function  : 手机号脱敏 → " + maskPhone.apply(d1.getPhone()));

        // 三个参数用 BiFunction
        BiFunction<Double, Integer, Double> total = (price, count) -> price * count;
        System.out.printf("bifunction: 88.5 元 × 4 = %.2f%n", total.apply(88.5, 4));

        // ---------- ③ Consumer<T>：消费（没有返回值） ----------
        // 抽象方法：void accept(T t)
        Consumer<String> printer = s -> System.out.println("consumer  : " + s);
        printer.accept("消费型接口只进不出，常用于打印/写日志/入库");

        // 链式消费：先做一件事再做另一件
        Consumer<Doctor> logIt = d -> System.out.println("consumer  : 处理医生 " + d.getName());
        Consumer<Doctor> saveIt = d -> System.out.println("consumer  : 已保存 " + d.getName());
        logIt.andThen(saveIt).accept(d1);

        // ---------- ④ Supplier<T>：提供（只出不进） ----------
        // 抽象方法：T get()
        Supplier<List<String>> newList = () -> Arrays.asList("默认值A", "默认值B");
        System.out.println("supplier  : " + newList.get());

        // Supplier 的真实价值：延迟创建。只有调用 get() 时才真正执行，
        // 常用于「需要时才创建对象」的场景（比如日志、默认配置）。
        Supplier<Doctor> defaultDoctor = () -> new Doctor("未分配", "-", "-", "-", "-", 0);
        System.out.println("supplier  : 兜底对象 → " + defaultDoctor.get().getName());

        System.out.println("\n【小结】");
        System.out.println("  Lambda 能写在哪，取决于目标接口是不是函数式接口（只有一个抽象方法）。");
        System.out.println("  方法签名决定了参数个数和返回值，不是随便写的。");
    }
}
