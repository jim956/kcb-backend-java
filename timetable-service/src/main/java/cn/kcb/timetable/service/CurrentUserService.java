package cn.kcb.timetable.service;

public interface CurrentUserService {
    long id(String authorization);

    long admin(String authorization);
}