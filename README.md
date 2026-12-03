# java-week3

> 周期：2026-11-30 ~ 2026-12-04
> 第三周练习仓库：**Java 8 新特性 / JDBC 与 Druid / 事务与索引**
> 独立仓库，与 `java-week1`、`java-week2` 无关。

## 📖 先读这个

**[第三周知识点精讲与实操手册.md](第三周知识点精讲与实操手册.md)** —— 六个知识点的完整讲解 + 实操路线。

| 你想干什么 | 看哪份 |
|---|---|
| 系统学一遍知识点（概念、原理、坑） | **知识点精讲与实操手册** ← 主要看这份 |
| 知道哪天该干什么、考核怎么对照 | 第三周学习计划 |
| 直接跑代码、看命令 | 本 README |

学习顺序：**手册第 1~6 章（先看懂）→ 第二部分实操路线（后动手）→ 第三部分 10 问自测**。

## 目录结构

```
java-week3/
├── pom.xml
├── README.md
├── 第三周学习计划（2026-11-30~12-04）.md
├── 第三周知识点精讲与实操手册.md    # ★ 知识点讲解 + 实操路线 + 自测
├── docs/
│   └── 索引结构示意图.html          # 考核项 3 的产出，可直接打印/截图
├── sql/
│   ├── 01_init.sql                 # 建库建表 + 8 条医生数据
│   ├── 02_index_lab.sql            # 5 组 EXPLAIN 实验（考核项 3）
│   └── 03_transaction.sql          # 隔离级别实验（需两个会话）
└── src/
    ├── main/java/com/week3/
    │   ├── model/Doctor.java        # 实体，对应 doctor 表
    │   ├── data/MockData.java       # 内存练习数据（和 SQL 一致）
    │   ├── lambda/
    │   │   ├── FunctionalInterfaceDemo.java   # 四大函数式接口
    │   │   └── LambdaDemo.java                # 语法 + 方法引用
    │   ├── stream/
    │   │   ├── StreamDemo.java                # 全套操作演示
    │   │   └── StreamPractice.java            # 考核项 1：20 个业务场景
    │   ├── optional/
    │   │   └── OptionalDemo.java              # 空值处理
    │   ├── jdbc/
    │   │   ├── DruidUtil.java                 # 连接池工具
    │   │   ├── DoctorDao.java                 # 考核项 2：增删改查
    │   │   └── JdbcCrudDemo.java              # 完整演示
    │   └── tx/
    │       └── TransactionDemo.java           # 事务模板与回滚
    ├── main/resources/
    │   └── druid.properties         # ⚠️ 需要改 password
    └── test/java/com/week3/
        ├── stream/StreamPracticeTest.java     # 9 个测试
        └── jdbc/DoctorDaoTest.java            # 10 个测试（H2 内存库）
```

## 快速开始

### 1. 跑测试（不需要 MySQL）

```bash
mvn test
```

预期输出：

```
Tests run: 10, Failures: 0, Errors: 0, Skipped: 0 -- DoctorDaoTest
Tests run: 9,  Failures: 0, Errors: 0, Skipped: 0 -- StreamPracticeTest
Tests run: 19, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

> `DoctorDaoTest` 用的是 **H2 内存库**，不需要本机装 MySQL 也能跑。

### 2. 跑 Stream / Lambda / Optional 演示（不需要数据库）

```bash
mvn exec:java -Dexec.mainClass=com.week3.lambda.LambdaDemo
mvn exec:java -Dexec.mainClass=com.week3.stream.StreamDemo
mvn exec:java -Dexec.mainClass=com.week3.stream.StreamPractice
mvn exec:java -Dexec.mainClass=com.week3.optional.OptionalDemo
```

> 中文乱码的话加 `export MAVEN_OPTS="-Dfile.encoding=UTF-8"`，或直接在 IDEA 里点绿三角。

### 3. 跑 JDBC 增删改查（需要 MySQL）

**前置两步，缺一不可：**

**① 建库建表**：Navicat 打开 `sql/01_init.sql`，`Ctrl+Shift+R` 全跑。执行完应该看到 8 条医生数据。

**② 改密码**：打开 `src/main/resources/druid.properties`，把这一行改掉：

```properties
password=请改成你的MySQL密码
```

**③ 跑**

```bash
# 方式一：密码已写进配置文件
mvn exec:java -Dexec.mainClass=com.week3.jdbc.JdbcCrudDemo

# 方式二：命令行临时传，不改文件
mvn exec:java -Dexec.mainClass=com.week3.jdbc.JdbcCrudDemo -Ddb.password=你的密码
```

预期会依次看到 9 个步骤的输出：查全部 → 新增 → 按 id 查 → 修改 → 单字段累加 → 按条件查 → 批量插入 → Stream 加工 → 删除。

## 考核项对照

| # | 考核指标 | 对应文件 | 怎么验 |
|---|---|---|---|
| 1 | 用 Stream 完成一组集合处理练习 | `StreamPractice.java` + `StreamPracticeTest.java` | `mvn test` 里 9 个测试全绿 |
| 2 | 用 JDBC + Druid 实现增删改查程序 | `DoctorDao.java` + `JdbcCrudDemo.java` + `DoctorDaoTest.java` | `mvn test` 10 个全绿 + 命令行跑通 |
| 3 | 画索引结构示意图 + 说明失效场景 | `docs/索引结构示意图.html` + `sql/02_index_lab.sql` | 能指着图讲「回表」，能说出 6 种失效场景 |

## 两个 Stream 练习题（已补全）

`StreamPractice.java` 末尾有两个练习题，**当前展示的是已补全的参考答案**，实现思路和注意事项保留在注释里：

| 练习题 | 方法 | 要做什么 | 实现要点 |
|---|---|---|---|
| 练习题 1 | `activeDoctorsByHospital` | 统计各医院**在岗**人数 | 先 `filter` 筛出在岗医生，再用 `groupingBy` 分组计数 |
| 练习题 2 | `toIdNameMap` | 列表转 `Map<id, name>` | `toMap` 传第三个参数处理重复 key，这里保留先出现的姓名 |

> 自己练习时，可以先删除对应方法体，再按照注释重写一遍，最后跑 `mvn test` 验证。测试中的“练习题 1 / 练习题 2”就是这两道题的验收用例。

## 环境

| 项 | 版本 |
|---|---|
| JDK | 1.8（`C:\Program Files\Eclipse Adoptium\jdk-8.0.502.7-hotspot`） |
| Maven | 3.9.x |
| MySQL | 8.0.46 |
| MySQL 驱动 | 8.0.29（`com.mysql.cj.jdbc.Driver`） |
| Druid | 1.2.20 |
| JUnit | 5.9.3 |
| H2 | 2.1.214（仅测试） |

## 常见报错对照

| 报错 | 原因 | 解决 |
|---|---|---|
| `Access denied for user 'root'@'localhost'` | 密码没改 | 改 `druid.properties` 的 `password` |
| `Unknown database 'demo_week3'` | 没建库 | 跑 `sql/01_init.sql` |
| `Table 'demo_week3.doctor' doesn't exist` | 没建表 | 同上 |
| `The server time zone value is unrecognized` | 缺 `serverTimezone` | url 里加 `serverTimezone=Asia/Shanghai` |
| `Public Key Retrieval is not allowed` | MySQL 8 的 `caching_sha2_password` | url 里加 `allowPublicKeyRetrieval=true` |
| `No compiler is provided` | `JAVA_HOME` 指到了 JRE | 指向 JDK 目录 |
| 控制台中文乱码 | Java 8 在 Windows 默认 GBK | `-Dfile.encoding=UTF-8` |
