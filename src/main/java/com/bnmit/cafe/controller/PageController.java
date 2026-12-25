package com.bnmit.cafe.controller;

import com.bnmit.cafe.dto.ApiDtos.MenusOverviewResponse;
import com.bnmit.cafe.dto.ApiDtos.StudentRegisterRequest;
import com.bnmit.cafe.exception.BusinessRuleException;
import com.bnmit.cafe.model.UserAccount;
import com.bnmit.cafe.security.CafeUserPrincipal;
import com.bnmit.cafe.service.AuthService;
import com.bnmit.cafe.service.CafeSettingsService;
import com.bnmit.cafe.service.MenuService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class PageController {

    private final MenuService menuService;
    private final AuthService authService;
    private final CafeSettingsService settingsService;

    public PageController(MenuService menuService,
                          AuthService authService,
                          CafeSettingsService settingsService) {
        this.menuService = menuService;
        this.authService = authService;
        this.settingsService = settingsService;
    }

    @GetMapping("/")
    public String home(@AuthenticationPrincipal CafeUserPrincipal user, Model model) {
        MenusOverviewResponse overview = menuService.getMenusOverview(false);
        model.addAttribute("overview", overview);
        model.addAttribute("announcement", settingsService.get(CafeSettingsService.KEY_ANNOUNCEMENT, ""));
        model.addAttribute("cafeLocation", settingsService.get(CafeSettingsService.KEY_CAFE_LOCATION, "BNMIT Bengaluru"));
        model.addAttribute("cafePhone", settingsService.get(CafeSettingsService.KEY_CAFE_PHONE, ""));
        model.addAttribute("currentUser", user);
        return "index";
    }

    @GetMapping("/login")
    public String login(@AuthenticationPrincipal CafeUserPrincipal user) {
        if (user != null) {
            return switch (user.getRole()) {
                case ADMIN -> "redirect:/admin/dashboard";
                case STAFF -> "redirect:/staff/dashboard";
                case STUDENT -> "redirect:/student/dashboard";
            };
        }
        return "login";
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        model.addAttribute("form", new StudentRegisterRequest());
        model.addAttribute("success", false);
        return "register";
    }

    @PostMapping("/register")
    public String registerSubmit(@Valid @ModelAttribute("form") StudentRegisterRequest form,
                                 BindingResult result,
                                 Model model) {
        if (result.hasErrors()) {
            model.addAttribute("success", false);
            return "register";
        }
        try {
            String token = authService.registerStudent(form);
            model.addAttribute("success", true);
            model.addAttribute("registeredEmail", form.getEmail());
            model.addAttribute("verificationLink", "/verify-email?token=" + token);
            return "register";
        } catch (BusinessRuleException ex) {
            model.addAttribute("success", false);
            model.addAttribute("errorMessage", ex.getMessage());
            return "register";
        }
    }

    @PostMapping("/auth/gmail-demo")
    public String gmailDemoSignIn(@RequestParam String email,
                                  @RequestParam(required = false) String fullName,
                                  @RequestParam(required = false) String usn,
                                  @RequestParam(required = false) String department,
                                  @RequestParam(defaultValue = "/login") String source,
                                  HttpServletRequest request,
                                  RedirectAttributes redirectAttributes) {
        try {
            UserAccount user = authService.findOrCreateGmailDemoStudent(email, fullName, usn, department);
            CafeUserPrincipal principal = new CafeUserPrincipal(user);
            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                    principal, null, principal.getAuthorities());
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);
            HttpSession session = request.getSession(true);
            session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
            return "redirect:/student/dashboard";
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("gmailError", ex.getMessage());
            return "redirect:" + ("/register".equals(source) ? "/register" : "/login");
        }
    }

    @GetMapping("/verify-email")
    public String verifyEmail(@RequestParam String token, Model model) {
        try {
            UserAccount verified = authService.verifyEmailToken(token);
            model.addAttribute("verified", true);
            model.addAttribute("verifiedEmail", verified.getEmail());
        } catch (BusinessRuleException ex) {
            model.addAttribute("verified", false);
            model.addAttribute("errorMessage", ex.getMessage());
        }
        return "verify-email";
    }

    @GetMapping("/access-denied")
    public String accessDenied() {
        return "access-denied";
    }

    @GetMapping("/student/dashboard")
    public String studentDashboard(@AuthenticationPrincipal CafeUserPrincipal user, Model model) {
        model.addAttribute("user", user);
        model.addAttribute("cafeLocation", settingsService.get(CafeSettingsService.KEY_CAFE_LOCATION, "BNMIT Bengaluru"));
        return "student/dashboard";
    }

    @GetMapping("/staff/dashboard")
    public String staffDashboard(@AuthenticationPrincipal CafeUserPrincipal user, Model model) {
        model.addAttribute("user", user);
        return "staff/dashboard";
    }

    @GetMapping("/admin/dashboard")
    public String adminDashboard(@AuthenticationPrincipal CafeUserPrincipal user, Model model) {
        model.addAttribute("user", user);
        return "admin/dashboard";
    }
}
