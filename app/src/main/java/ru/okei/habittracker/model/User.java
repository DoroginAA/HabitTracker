package ru.okei.habittracker.model;

/** Профиль пользователя Firebase Authentication + данные документа users/{uid}. */
public class User {
    public String id;
    public String username;
    public String email;
    public String createdAt;
    public String lastLoginAt;
}
