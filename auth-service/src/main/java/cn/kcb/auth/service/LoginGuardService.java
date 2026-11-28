package cn.kcb.auth.service;

public interface LoginGuardService {
    void check(String login, String source);

    void failed(String login, String source);
}