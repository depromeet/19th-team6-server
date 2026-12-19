package com.example.demo.service.group.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class AsyncChatEventPublisherTest {

    @Test
    void 호출한_스레드를_붙잡지_않고_같은_그룹은_순서대로_보낸다() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        List<ChatEvent> sent = new CopyOnWriteArrayList<>();
        List<String> threads = new CopyOnWriteArrayList<>();
        AsyncChatEventPublisher publisher = new AsyncChatEventPublisher(event -> {
            await(release);
            threads.add(Thread.currentThread().getName());
            sent.add(event);
        }, 4, 100);

        for (long id = 1; id <= 20; id++) {
            publisher.publish(ChatEvent.message(7L, id));
        }
        assertThat(sent).isEmpty(); // 브로커가 막혀 있어도 publish 는 바로 돌아온다
        release.countDown();
        publisher.destroy();

        assertThat(sent).extracting(ChatEvent::id)
                .containsExactly(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L, 12L, 13L, 14L, 15L, 16L, 17L, 18L,
                        19L, 20L);
        assertThat(threads).allSatisfy(name -> assertThat(name).startsWith("chat-event-"));
    }

    @Test
    void 큐가_가득_차면_버리고_예외를_던지지_않는다() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        List<ChatEvent> sent = new CopyOnWriteArrayList<>();
        AsyncChatEventPublisher publisher = new AsyncChatEventPublisher(event -> {
            started.countDown();
            await(release);
            sent.add(event);
        }, 1, 1);

        publisher.publish(ChatEvent.message(1L, 1L));
        assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
        publisher.publish(ChatEvent.message(1L, 2L)); // 큐에 1개
        assertThatCode(() -> publisher.publish(ChatEvent.message(1L, 3L))).doesNotThrowAnyException(); // 버림
        release.countDown();
        publisher.destroy();

        assertThat(sent).extracting(ChatEvent::id).containsExactly(1L, 2L);
    }

    @Test
    void 브로커_예외가_나도_다음_이벤트를_계속_보낸다() throws Exception {
        List<ChatEvent> sent = new CopyOnWriteArrayList<>();
        AsyncChatEventPublisher publisher = new AsyncChatEventPublisher(event -> {
            if (event.id() == 1L) {
                throw new IllegalStateException("broker down");
            }
            sent.add(event);
        }, 1, 10);

        publisher.publish(ChatEvent.message(1L, 1L));
        publisher.publish(ChatEvent.message(1L, 2L));
        publisher.destroy();

        assertThat(sent).extracting(ChatEvent::id).containsExactly(2L);
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
