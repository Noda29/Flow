package app.flow.community.application;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Chats are created lazily on first use, so parallel first requests race to create the same row. No test
 * transaction here: every call must commit on its own connection, exactly like concurrent HTTP requests. The test
 * cleans up its own rows afterwards.
 */
@IntegrationTest
class ChatCreationConcurrencyIT {

    private static final int THREADS = 8;

    private final CommunityService service;
    private final JdbcClient jdbc;

    private long group;
    private long anna;
    private long boris;

    @Autowired
    ChatCreationConcurrencyIT(CommunityService service, JdbcClient jdbc) {
        this.service = service;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        group = jdbc.sql("insert into study_groups (code) values ('RACE-IT') returning id")
                .query(Long.class)
                .single();
        anna = student("race-anna@flow.kg", "Анна");
        boris = student("race-boris@flow.kg", "Борис");
    }

    @AfterEach
    void cleanUp() {
        // Chats and messages cascade from users (direct) and from the group (group chat).
        jdbc.sql("delete from users where id in (:a, :b)")
                .param("a", anna)
                .param("b", boris)
                .update();
        jdbc.sql("delete from study_groups where id = :g").param("g", group).update();
    }

    @Test
    void should_createOneGroupChatWithoutErrors_when_firstVisitsRunInParallel() throws Exception {
        List<List<ChatView>> results = inParallel(i -> service.chats(i % 2 == 0 ? anna : boris));

        long groupChats = jdbc.sql("select count(*) from chats where study_group_id = :g")
                .param("g", group)
                .query(Long.class)
                .single();
        assertThat(groupChats).isEqualTo(1);
        Long chatId = results.getFirst().getFirst().id();
        assertThat(results)
                .allSatisfy(chats -> assertThat(chats).extracting(ChatView::id).containsExactly(chatId));
    }

    @Test
    void should_returnOneDirectChatWithoutErrors_when_bothSidesOpenItAtOnce() throws Exception {
        List<Long> ids =
                inParallel(i -> i % 2 == 0 ? service.openDirect(anna, boris) : service.openDirect(boris, anna));

        assertThat(ids).containsOnly(ids.getFirst());
        long directChats = jdbc.sql("select count(*) from chats where user_low = :low and user_high = :high")
                .param("low", Math.min(anna, boris))
                .param("high", Math.max(anna, boris))
                .query(Long.class)
                .single();
        assertThat(directChats).isEqualTo(1);
    }

    /** Runs the call on {@link #THREADS} threads released at the same moment; any exception fails the test. */
    private <T> List<T> inParallel(IndexedCall<T> call) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                int index = i;
                Callable<T> task = () -> {
                    start.await();
                    return call.run(index);
                };
                futures.add(pool.submit(task));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS)); // rethrows a failure as ExecutionException
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    @FunctionalInterface
    private interface IndexedCall<T> {
        T run(int index);
    }

    private long student(String email, String name) {
        return jdbc.sql("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', :e, 'x', :n, :g) returning id")
                .param("e", email)
                .param("n", name)
                .param("g", group)
                .query(Long.class)
                .single();
    }
}
