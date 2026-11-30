package com.week3.model;

import java.time.LocalDateTime;

/**
 * 医生实体，对应 demo_week3.doctor 表。
 *
 * <p>【为什么字段类型这么选】
 * <table border="1">
 *   <tr><th>字段</th><th>Java 类型</th><th>理由</th></tr>
 *   <tr><td>id</td><td>Long</td><td>用包装类不用 long：数据库里 id 可能是 null（新建对象未入库时）</td></tr>
 *   <tr><td>consultCount</td><td>Integer</td><td>同上，允许 null 才能表达「还没统计过」</td></tr>
 *   <tr><td>status</td><td>Integer</td><td>0/1 用 Integer，实际项目也常用枚举</td></tr>
 *   <tr><td>createTime</td><td>LocalDateTime</td><td>Java 8 新时间 API，替代老掉牙的 java.util.Date</td></tr>
 * </table>
 *
 * <p>【为什么用包装类而不是基本类型】
 * 基本类型 {@code int} 默认值是 0，无法区分「真的是 0」和「没有值」。
 * 数据库字段允许 NULL 时，Java 侧必须用包装类，否则 0 会污染业务判断。
 * 这也是 MyBatis 查出来的对象里全是 Long/Integer 的原因。
 */
public class Doctor {

    private Long id;
    private String name;
    private String hospital;
    private String title;
    private String department;
    private String phone;
    private Integer consultCount;
    private Integer status;
    private LocalDateTime createTime;

    /** 无参构造：MyBatis / 反射创建对象时需要 */
    public Doctor() {
    }

    /** 新增时用的构造（id 和 createTime 由数据库生成） */
    public Doctor(String name, String hospital, String title,
                  String department, String phone, Integer consultCount) {
        this.name = name;
        this.hospital = hospital;
        this.title = title;
        this.department = department;
        this.phone = phone;
        this.consultCount = consultCount;
        this.status = 1;
    }

    /**
     * 判断是否「高接诊量医生」。
     *
     * <p>单独抽成方法而不是散在 Stream 里写 {@code d -> d.getConsultCount() > 800}，
     * 是因为这个业务口径以后会变（比如改成按科室分档），抽出来只改一处。
     * 这也叫「把魔法数字变成有名字的方法」。
     */
    public boolean isHighVolume() {
        return consultCount != null && consultCount > 800;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getHospital() { return hospital; }
    public void setHospital(String hospital) { this.hospital = hospital; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public Integer getConsultCount() { return consultCount; }
    public void setConsultCount(Integer consultCount) { this.consultCount = consultCount; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    @Override
    public String toString() {
        return String.format("%-4s %-6s %-14s %-10s %-10s %6d %s",
                id, name, hospital, title, department,
                consultCount == null ? 0 : consultCount,
                status != null && status == 1 ? "在岗" : "停用");
    }
}
