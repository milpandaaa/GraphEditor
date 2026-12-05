package com.grapheditor.web;

import com.grapheditor.user.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class UserForm {

    @NotBlank(message = "Укажите имя пользователя")
    @Pattern(regexp = "[A-Za-z0-9._-]{3,64}", message = "Имя: 3–64 символа, латиница, цифры, точка, _ или -")
    private String username;

    @NotBlank(message = "Укажите пароль")
    @Size(min = 8, max = 72, message = "Пароль: от 8 до 72 символов")
    private String password;

    @NotNull(message = "Выберите роль")
    private Role role = Role.USER;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }
}
