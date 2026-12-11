package com.ponleu.service;

import com.ponleu.entity.UserAccount;
import java.net.URI;
import java.time.Duration;

public interface PasswordResetMailer {

    void send(UserAccount user, URI resetLink, Duration validFor);
}
