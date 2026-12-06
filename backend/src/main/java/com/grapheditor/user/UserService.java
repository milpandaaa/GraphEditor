package com.grapheditor.user;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, RoleRepository roles, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<AppUser> findAll() {
        return users.findAllByOrderByUsernameAsc();
    }

    @Transactional
    public void create(String username, String rawPassword, String roleCode) {
        create(username, rawPassword, roleCode, null);
    }

    @Transactional
    public void create(String username, String rawPassword, String roleCode, String fullName) {
        if (users.existsByUsername(username)) {
            throw new IllegalArgumentException("Пользователь с таким именем уже есть");
        }
        AppRole role = roles.findByCode(roleCode)
                .orElseThrow(() -> new IllegalArgumentException("Неизвестная роль"));
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setFullName(blankToNull(fullName));
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setEnabled(true);
        user.setRole(role);
        users.save(user);
    }

    @Transactional
    public void changePassword(Long id, String rawPassword) {
        if (rawPassword == null || rawPassword.length() < 8 || rawPassword.length() > 72) {
            throw new IllegalArgumentException("Пароль: от 8 до 72 символов");
        }
        AppUser user = users.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Пользователь не найден"));
        user.setPassword(passwordEncoder.encode(rawPassword));
    }

    @Transactional
    public void setEnabled(Long id, boolean enabled, String currentUsername) {
        AppUser user = users.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Пользователь не найден"));
        if (!enabled && user.getUsername().equals(currentUsername)) {
            throw new IllegalArgumentException("Нельзя отключить свою учётную запись");
        }
        if (!enabled && user.isEnabled() && "ADMIN".equals(user.getRole().getCode())
                && users.countEnabledWithRole("ADMIN") <= 1) {
            throw new IllegalArgumentException("Нельзя отключить последнего активного администратора");
        }
        user.setEnabled(enabled);
    }

    @Transactional
    public void delete(Long id, String currentUsername) {
        AppUser user = users.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Пользователь не найден"));
        if (user.getUsername().equals(currentUsername)) {
            throw new IllegalArgumentException("Нельзя удалить свою учётную запись");
        }
        if ("ADMIN".equals(user.getRole().getCode()) && user.isEnabled()
                && users.countEnabledWithRole("ADMIN") <= 1) {
            throw new IllegalArgumentException("Нельзя удалить последнего активного администратора");
        }
        users.delete(user);
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
