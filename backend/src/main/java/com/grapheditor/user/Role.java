package com.grapheditor.user;

public enum Role {
    USER("Пользователь"),
    ADMIN("Администратор");

    private final String title;

    Role(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }
}
