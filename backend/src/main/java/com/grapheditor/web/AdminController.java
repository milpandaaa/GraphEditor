package com.grapheditor.web;

import com.grapheditor.user.RoleRepository;
import com.grapheditor.user.UserService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserService userService;
    private final RoleRepository roles;

    public AdminController(UserService userService, RoleRepository roles) {
        this.userService = userService;
        this.roles = roles;
    }

    @GetMapping
    public String page(Authentication authentication, Model model) {
        prepare(authentication, model);
        return "admin";
    }

    @PostMapping("/users")
    public String create(@Valid @ModelAttribute("form") UserForm form,
                         BindingResult bindingResult,
                         Authentication authentication,
                         Model model,
                         RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            prepare(authentication, model);
            return "admin";
        }
        try {
            userService.create(form.getUsername(), form.getPassword(), form.getRole(), form.getFullName());
        } catch (IllegalArgumentException ex) {
            bindingResult.rejectValue("username", "duplicate", ex.getMessage());
            prepare(authentication, model);
            return "admin";
        }
        redirect.addFlashAttribute("message", "Пользователь создан");
        return "redirect:/admin";
    }

    @PostMapping("/users/{id}/password")
    public String changePassword(@PathVariable Long id,
                                 @RequestParam String password,
                                 RedirectAttributes redirect) {
        try {
            userService.changePassword(id, password);
            redirect.addFlashAttribute("message", "Пароль изменён");
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin";
    }

    @PostMapping("/users/{id}/enabled")
    public String setEnabled(@PathVariable Long id,
                             @RequestParam boolean enabled,
                             Authentication authentication,
                             RedirectAttributes redirect) {
        try {
            userService.setEnabled(id, enabled, authentication.getName());
            redirect.addFlashAttribute("message", enabled ? "Пользователь включён" : "Пользователь отключён");
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin";
    }

    @PostMapping("/users/{id}/delete")
    public String delete(@PathVariable Long id,
                         Authentication authentication,
                         RedirectAttributes redirect) {
        try {
            userService.delete(id, authentication.getName());
            redirect.addFlashAttribute("message", "Пользователь удалён");
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin";
    }

    private void prepare(Authentication authentication, Model model) {
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new UserForm());
        }
        model.addAttribute("users", userService.findAll());
        model.addAttribute("roles", roles.findAllByOrderByIdAsc());
        model.addAttribute("currentUsername", authentication.getName());
    }
}
