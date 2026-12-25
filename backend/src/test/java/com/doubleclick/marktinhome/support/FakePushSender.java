package com.doubleclick.marktinhome.support;

import com.doubleclick.marktinhome.notification.Push;
import com.doubleclick.marktinhome.notification.PushSender;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Records pushes instead of sending them; can be told to throw or to report invalid tokens. */
@TestConfiguration
public class FakePushSender implements PushSender {

    public record Sent(List<String> tokens, Push push, String threadName) {
    }

    private final List<Sent> sent = new CopyOnWriteArrayList<>();
    private volatile boolean failing;
    private volatile List<String> invalid = List.of();

    @Bean
    @Primary
    public FakePushSender fakePushSender() {
        return this;
    }

    @Override
    public List<String> send(List<String> tokens, Push push) {
        sent.add(new Sent(new ArrayList<>(tokens), push, Thread.currentThread().getName()));
        if (failing) throw new IllegalStateException("push down");
        return invalid;
    }

    public List<Sent> sent() {
        return sent;
    }

    public void failWith(boolean failing) {
        this.failing = failing;
    }

    public void reportInvalid(List<String> tokens) {
        this.invalid = List.copyOf(tokens);
    }

    public void clear() {
        sent.clear();
        failing = false;
        invalid = List.of();
    }
}
