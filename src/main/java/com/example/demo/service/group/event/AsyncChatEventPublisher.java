package com.example.demo.service.group.event;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 요청 스레드(와 그 DB 커넥션)를 붙잡지 않도록 별도 작업 스레드에서 {@link ChatEventBroker} 로 넘긴다.
 * <ul>
 *     <li>작업 스레드 workers 개, 각자 단일 스레드라 groupId 로 고른 같은 스레드에 들어간 이벤트는 순서대로 처리된다.</li>
 *     <li>스레드마다 큐는 queue-capacity 개까지. 가득 차면 버리고 경고 로그만 남긴다
 *         (앱은 GET /messages?afterId= 로 빠진 메시지를 채운다).</li>
 *     <li>브로커 예외도 로그만 남기고 다음 이벤트를 계속 처리한다.</li>
 * </ul>
 */
@Slf4j
@Component
public class AsyncChatEventPublisher implements ChatEventPublisher, DisposableBean {

    private final ChatEventBroker broker;
    private final List<ThreadPoolExecutor> workers;

    public AsyncChatEventPublisher(ChatEventBroker broker,
                                   @Value("${chat.publisher.workers:4}") int workerCount,
                                   @Value("${chat.publisher.queue-capacity:1000}") int queueCapacity) {
        this.broker = broker;
        List<ThreadPoolExecutor> list = new ArrayList<>(workerCount);
        for (int i = 0; i < workerCount; i++) {
            String name = "chat-event-" + i;
            list.add(new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
                    new LinkedBlockingQueue<>(queueCapacity),
                    runnable -> {
                        Thread thread = new Thread(runnable, name);
                        thread.setDaemon(true);
                        return thread;
                    },
                    new ThreadPoolExecutor.AbortPolicy()));
        }
        this.workers = List.copyOf(list);
    }

    @Override
    public void publish(ChatEvent event) {
        try {
            workerOf(event.groupId()).execute(() -> send(event));
        } catch (RejectedExecutionException e) {
            log.warn("채팅 이벤트 큐가 가득 차서 버림 {}", event);
        }
    }

    private void send(ChatEvent event) {
        try {
            broker.send(event);
        } catch (RuntimeException e) {
            log.warn("채팅 이벤트 전달 실패 {}: {}", event, e.toString());
            log.debug("채팅 이벤트 전달 실패 상세", e);
        }
    }

    private ThreadPoolExecutor workerOf(Long groupId) {
        return workers.get(Math.floorMod(Long.hashCode(groupId), workers.size()));
    }

    @Override
    public void destroy() throws InterruptedException {
        workers.forEach(ExecutorService::shutdown);
        for (ExecutorService worker : workers) {
            if (!worker.awaitTermination(3, TimeUnit.SECONDS)) {
                worker.shutdownNow();
            }
        }
    }
}
