package com.doubleclick.marktinhome.auth;

public interface ResetCodeSender {
    void send(String email, String code);
}
