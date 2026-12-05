package com.grapheditor.user;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<AppUser> findAll() {
        return users.findAllByOrderByUsernameAsc();
    }

    @Transactional
    public void create(String username, String rawPassword, Role role) {
        if (users.existsByUsername(username)) {
            throw new IllegalArgumentException("Пользователь с таким именем уже есть");
        }
        AppUser user = new AppUser();
        user.setUsername(username);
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
        if (!enabled && user.isEnabled() && user.getRole() == Role.ADMIN
                && users.countByRoleAndEnabledTrue(Role.ADMIN) <= 1) {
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
        if (user.getRole() == Role.ADMIN && user.isEnabled()
                && users.countByRoleAndEnabledTrue(Role.ADMIN) <= 1) {
            throw new IllegalArgumentException("Нельзя удалить последнего активного администратора");
        }
        users.delete(user);
    }
}
