package com.grapheditor.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class UserForm {

    @NotBlank(message = "Укажите имя пользователя")
    @Pattern(regexp = "[A-Za-z0-9._-]{3,64}", message = "Имя: 3–64 символа, латиница, цифры, точка, _ или -")
    private String username;

    @Size(max = 255, message = "ФИО: не длиннее 255 символов")
    private String fullName;

    @NotBlank(message = "Укажите пароль")
    @Size(min = 8, max = 72, message = "Пароль: от 8 до 72 символов")
    private String password;

    @NotBlank(message = "Выберите роль")
    private String role = "USER";

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }
}
