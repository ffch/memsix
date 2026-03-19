package cn.pomit.memsix.template;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class AsyncTemplate {

    // 线程池参数，可以根据业务修改
    private static final int CORE_POOL_SIZE = 4;
    private static final int MAX_POOL_SIZE = 8;
    private static final int QUEUE_SIZE = 1000;

    // Holder类，线程池实例在这里懒加载
    private static class ExecutorHolder {
        private static final ThreadPoolExecutor INSTANCE = new ThreadPoolExecutor(
                CORE_POOL_SIZE,
                MAX_POOL_SIZE,
                60L,
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(QUEUE_SIZE),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    static {
        // 注册JVM钩子，JVM关闭时调用shutdown
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("JVM退出，关闭线程池...");
            shutdown();
        }));
    }

    // 获取线程池实例（懒加载）
    private static ThreadPoolExecutor getExecutor() {
        return ExecutorHolder.INSTANCE;
    }

    // 任务提交方法
    public static void submitTask(Runnable task) {
        getExecutor().submit(task);
    }

    // 关闭线程池
    public static void shutdown() {
        getExecutor().shutdown();
    }
}
