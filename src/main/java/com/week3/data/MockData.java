package com.week3.data;

import com.week3.model.Doctor;

import java.util.ArrayList;
import java.util.List;

/**
 * 练习数据源。
 *
 * <p>和 {@code sql/01_init.sql} 里的 8 条数据完全一致——
 * 这样「内存里跑 Stream」和「数据库里查 JDBC」用的是同一批人，结果能对上。
 * 真实项目里我们也会用同样的构造器造测试数据（叫 fixture）。
 */
public final class MockData {

    private MockData() {
        throw new AssertionError("工具类不允许实例化");
    }

    /** 8 位医生：3 家医院、5 个科室、1 个停用 */
    public static List<Doctor> doctors() {
        List<Doctor> list = new ArrayList<>();
        list.add(doctor(1L, "徐海燕", "市第一人民医院", "主任医师", "心血管内科", "13800008801", 1280, 1));
        list.add(doctor(2L, "邓志强", "市第一人民医院", "副主任医师", "心血管内科", "13800008802", 860, 1));
        list.add(doctor(3L, "王丽娟", "市第一人民医院", "主治医师", "呼吸内科", "13800008803", 420, 1));
        list.add(doctor(4L, "李明轩", "市中心医院", "主任医师", "神经内科", "13800008804", 1530, 1));
        list.add(doctor(5L, "张文博", "市中心医院", "主治医师", "神经内科", "13800008805", 310, 0));
        list.add(doctor(6L, "陈晓雨", "市中心医院", "副主任医师", "消化内科", "13800008806", 690, 1));
        list.add(doctor(7L, "刘建国", "仁和中医医院", "主任医师", "中医内科", "13800008807", 980, 1));
        list.add(doctor(8L, "赵梦琪", "仁和中医医院", "主治医师", "中医内科", "13800008808", 250, 1));
        return list;
    }

    public static Doctor doctor(Long id, String name, String hospital, String title,
                                String dept, String phone, int count, int status) {
        Doctor d = new Doctor(name, hospital, title, dept, phone, count);
        d.setId(id);
        d.setStatus(status);
        return d;
    }
}
