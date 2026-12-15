package com.clinic.appointment.support;

import org.hibernate.resource.jdbc.spi.StatementInspector;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 记下 Hibernate 实际发出的 SQL，用来确认号源查询带了 {@code FOR UPDATE}、更新带了 version。
 */
public class SqlCaptureInspector implements StatementInspector {

    private static final long serialVersionUID = 1L;
    private static final CopyOnWriteArrayList<String> SQL = new CopyOnWriteArrayList<>();

    public static void clear() {
        SQL.clear();
    }

    public static List<String> statements() {
        return List.copyOf(SQL);
    }

    @Override
    public String inspect(String sql) {
        if (sql != null) {
            SQL.add(sql);
        }
        return sql;
    }
}
