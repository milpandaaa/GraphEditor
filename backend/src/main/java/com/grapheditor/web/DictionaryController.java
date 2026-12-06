package com.grapheditor.web;

import com.grapheditor.risk.RiskReadService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin/dictionaries")
public class DictionaryController {

    private final RiskReadService risks;

    public DictionaryController(RiskReadService risks) {
        this.risks = risks;
    }

    @GetMapping
    public String page(Model model) {
        fill(model);
        return "dictionaries";
    }

    @PostMapping
    public String add(@RequestParam String table,
                      @RequestParam int code,
                      @RequestParam String name,
                      @RequestParam(required = false) String description,
                      Model model) {
        try {
            if (name.isBlank()) {
                model.addAttribute("errorMessage", "Укажите наименование.");
            } else {
                risks.addDictionaryEntry(table, code, name.trim(), description);
                model.addAttribute("message", "Запись словаря сохранена.");
            }
        } catch (DataIntegrityViolationException exception) {
            model.addAttribute("errorMessage", "Код или наименование уже есть в этом словаре.");
        } catch (IllegalArgumentException exception) {
            model.addAttribute("errorMessage", "Неизвестный словарь.");
        }
        fill(model);
        return "dictionaries";
    }

    private void fill(Model model) {
        model.addAttribute("prodTypes", risks.dictionary("dict_prod_type"));
        model.addAttribute("riskTypes", risks.dictionary("dict_risk_type"));
        model.addAttribute("procTypes", risks.dictionary("dict_proc_type"));
    }
}
