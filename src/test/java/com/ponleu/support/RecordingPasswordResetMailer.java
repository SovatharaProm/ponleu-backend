package com.ponleu.support;

import com.ponleu.entity.UserAccount;
import com.ponleu.service.PasswordResetMailer;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Component
@Primary
public class RecordingPasswordResetMailer implements PasswordResetMailer {

    public record SentLink(String email, URI link) {
    }

    private final List<SentLink> sent = new CopyOnWriteArrayList<>();

    @Override
    public void send(UserAccount user, URI resetLink, Duration validFor) {
        sent.add(new SentLink(user.getEmail(), resetLink));
    }

    public Optional<URI> lastLinkTo(String email) {
        return sent.reversed().stream().filter(link -> link.email().equals(email)).map(SentLink::link).findFirst();
    }

    public long countTo(String email) {
        return sent.stream().filter(link -> link.email().equals(email)).count();
    }
}
