package com.clinic.appointment.support;

import org.springframework.aop.support.AopUtils;
import org.springframework.context.ApplicationContext;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * 定时任务入口。骨架还没有承载这三个方法的类，这里按方法名找到唯一的业务 Bean 再调用。
 * 后端把无参 public 方法放到同一个 Spring Bean 上之后，用例里的调用不用改，去掉 {@code @Disabled} 即可。
 */
public final class ScheduledJobs {

    private final ApplicationContext context;
    private Object target;

    public ScheduledJobs(ApplicationContext context) {
        this.context = context;
    }

    public void releaseExpiredUnpaid() {
        invoke("releaseExpiredUnpaid");
    }

    public void markNoShows() {
        invoke("markNoShows");
    }

    public void generateReminders() {
        invoke("generateReminders");
    }

    private void invoke(String name) {
        Object bean = bean();
        try {
            Method method = bean.getClass().getMethod(name);
            method.invoke(bean);
        } catch (InvocationTargetException ex) {
            Throwable cause = ex.getCause() == null ? ex : ex.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("调用 " + name + " 失败", cause);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("定时任务 Bean 上没有可调用的 " + name + "()", ex);
        }
    }

    private Object bean() {
        if (target != null) {
            return target;
        }
        List<String> matched = new ArrayList<>();
        Object maintenance = null;
        Object fallback = null;
        for (String name : context.getBeanDefinitionNames()) {
            Class<?> type = context.getType(name);
            if (type == null || !type.getName().contains("com.clinic.appointment")) {
                continue;
            }
            if (type.getName().contains(".support.")) {
                continue;
            }
            Object bean = context.getBean(name);
            Class<?> userType = AopUtils.getTargetClass(bean);
            if (!declaresJobMethods(userType)) {
                continue;
            }
            matched.add(name + ":" + userType.getName());
            if (userType.getSimpleName().contains("Maintenance")) {
                maintenance = bean;
            } else if (fallback == null) {
                fallback = bean;
            }
        }
        Object found = maintenance != null ? maintenance : fallback;
        if (found == null) {
            throw new IllegalStateException(
                    "容器里没有同时提供 releaseExpiredUnpaid()、markNoShows()、generateReminders() 的 Bean");
        }
        if (maintenance == null && matched.size() > 1) {
            throw new IllegalStateException("定时任务 Bean 不唯一，且没有 Maintenance 业务入口：" + matched);
        }
        target = found;
        return found;
    }

    private static boolean declaresJobMethods(Class<?> type) {
        try {
            type.getMethod("releaseExpiredUnpaid");
            type.getMethod("markNoShows");
            type.getMethod("generateReminders");
            return true;
        } catch (NoSuchMethodException ex) {
            return false;
        }
    }
}
