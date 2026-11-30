package com.week3.lambda;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Lambda 语法与方法引用。
 *
 * <p>【为什么 Java 8 要加 Lambda】
 * 以前给接口传一段逻辑，只能写匿名内部类，5 行代码干 1 行的事：
 * <pre>
 * // Java 7：排序
 * list.sort(new Comparator&lt;String&gt;() {
 *     public int compare(String a, String b) { return a.length() - b.length(); }
 * });
 *
 * // Java 8
 * list.sort((a, b) -&gt; a.length() - b.length());
 * </pre>
 * Lambda 把「传递行为」变成了和传递数据一样简单的事，这才有了后面的 Stream。
 *
 * <p>【前端对照】
 * Java 的 {@code list.stream().filter(x -> x > 3)} ≈ JS 的 {@code arr.filter(x => x > 3)}，
 * 区别是 Java 必须先 {@code stream()} 转一下，而且中间操作是惰性的。
 */
public class LambdaDemo {

    public static void main(String[] args) {

        // ================================================================
        // 一、Lambda 的写法演变（同一个功能，三种写法）
        // ================================================================

        System.out.println("===== 一、三种写法 =====");

        // ① 匿名内部类（Java 7 及以前，啰嗦）
        Runnable r1 = new Runnable() {
            @Override
            public void run() {
                System.out.println("匿名内部类：hello");
            }
        };
        r1.run();

        // ② Lambda（Java 8）
        Runnable r2 = () -> System.out.println("Lambda    ：hello");
        r2.run();

        // ③ 方法引用（Lambda 的进一步简写，前提是「方法已经存在」）
        Runnable r3 = LambdaDemo::printHello;   // 静态方法引用
        r3.run();

        // ================================================================
        // 二、Lambda 的参数写法（能省则省）
        // ================================================================

        System.out.println("\n===== 二、参数写法的省略规则 =====");

        Comparator<String> c1 = (String a, String b) -> a.length() - b.length();  // 全写
        Comparator<String> c2 = (a, b) -> a.length() - b.length();                // 省略类型（最常见）
        // Comparator<String> c3 = a, b -> ...       // ❌ 只有一个参数时才能省括号，两个不能省

        List<String> names = new ArrayList<>(Arrays.asList("张三", "李四四", "王五五五"));
        names.sort(c2);
        System.out.println("按长度排序：" + names);

        // 单参数 + 单表达式：连括号和 return 都能省
        Function<String, Integer> len1 = (String s) -> { return s.length(); };
        Function<String, Integer> len2 = s -> s.length();
        System.out.println("两行写法结果一致：" + len1.apply("abc") + " / " + len2.apply("abc"));

        // ================================================================
        // 三、方法引用（四种形式）
        // ================================================================
        //
        // 前提：Lambda 体里「只是调了一个已存在的方法，没有别的逻辑」，才能简化成方法引用。
        // 写法：类名::方法名 或 对象::方法名
        //
        //   ① 静态方法      类名::静态方法        Integer::parseInt
        //   ② 实例方法      对象::实例方法        System.out::println
        //   ③ 类的方法      类名::实例方法        String::length     （把第一个参数当调用者）
        //   ④ 构造方法      类名::new             Doctor::new

        System.out.println("\n===== 三、方法引用 =====");

        // ① 静态方法引用：等价于 s -> Integer.parseInt(s)
        Function<String, Integer> parse = Integer::parseInt;
        System.out.println("① 静态方法引用 Integer::parseInt → " + parse.apply("123"));

        // ② 对象方法引用：等价于 s -> System.out.println(s)
        List<String> tags = Arrays.asList("内科", "外科", "儿科");
        tags.forEach(System.out::println);

        // ③ 类的方法引用：等价于 s -> s.length()
        //    规则：第一个参数当「调用者」，后面的参数当「方法入参」
        Function<String, Integer> strLen = String::length;
        System.out.println("③ 类方法引用 String::length → " + strLen.apply("后端"));

        // ④ 构造方法引用：等价于 s -> new StringBuilder(s)
        Function<String, StringBuilder> sb = StringBuilder::new;
        System.out.println("④ 构造方法引用 StringBuilder::new → " + sb.apply("ab").append("cd"));

        // ================================================================
        // 四、变量捕获：Lambda 里只能用「事实不变」的外部变量
        // ================================================================

        System.out.println("\n===== 四、变量捕获 =====");

        String prefix = "医生：";       // 外部局部变量
        List<String> collected = new ArrayList<>();
        List<String> source = Arrays.asList("徐海燕", "邓志强");

        source.forEach(name -> {
            // prefix 在这里是「只读」的，不能 prefix = "xx" 重新赋值
            collected.add(prefix + name);
        });
        System.out.println("捕获外部变量：" + collected);

        // ⚠️ 为什么不能用 int i 在 lambda 里 i++ ？
        //    Java 的 Lambda 捕获的是**值的副本**，不是引用。
        //    如果允许修改，那改的是副本还是原变量就说不清了，干脆禁止。
        //    JS 的闭包捕获的是引用，所以 JS 里可以改外部变量——这是两边最大的差异之一。

        // 想在 Lambda 里「累加」，得用数组或 AtomicInteger 这种容器绕过限制（能跑但不优雅）
        int[] counter = {0};
        source.forEach(n -> counter[0]++);
        System.out.println("用数组绕过限制计数：" + counter[0] + "（仅演示，实际用 count() 更好）");

        // ================================================================
        // 五、两个必踩的坑
        // ================================================================

        System.out.println("\n===== 五、两个坑 =====");

        // 坑 1：Lambda 里的 this 指向「外层对象」，不是匿名类自己
        //       匿名内部类的 this 指向匿名类，Lambda 的 this 指向定义它的那个类。
        //       这也是 Lambda 不算「内部类」的原因——它不产生新的作用域。

        // 坑 2：写错分号 / 漏括号，报错位置往往在下一行
        //       Lambda 体是表达式时可以省分号，是语句块时必须写完整。

        System.out.println("Lambda 的 this 指向外层对象，和匿名内部类不同");
        System.out.println("Lambda 不产生新作用域，所以不能定义和外部同名的变量");
    }

    public static void printHello() {
        System.out.println("方法引用  ：hello");
    }

    /** 供方法引用演示用的「提供者」 */
    static Supplier<String> defaultName() {
        return () -> "未命名";
    }
}
