package com.bnmit.cafe.service;

import com.bnmit.cafe.dto.ApiDtos.CreateStaffRequest;
import com.bnmit.cafe.dto.ApiDtos.StudentRegisterRequest;
import com.bnmit.cafe.dto.ApiDtos.UserSummaryDto;
import com.bnmit.cafe.exception.BusinessRuleException;
import com.bnmit.cafe.exception.ResourceNotFoundException;
import com.bnmit.cafe.model.*;
import com.bnmit.cafe.model.enums.NotificationType;
import com.bnmit.cafe.model.enums.Role;
import com.bnmit.cafe.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private final UserAccountRepository userAccountRepository;
    private final StudentRepository studentRepository;
    private final StaffRepository staffRepository;
    private final AdminRepository adminRepository;
    private final EmailVerificationTokenRepository tokenRepository;
    private final NotificationService notificationService;
    private final PasswordEncoder passwordEncoder;
    private final CafeClockService clockService;

    @Value("${cafe.email-domain:bnmit.in}")
    private String emailDomain;

    @Value("${cafe.enforce-college-email:false}")
    private boolean enforceCollegeEmail;

    public AuthService(UserAccountRepository userAccountRepository,
                       StudentRepository studentRepository,
                       StaffRepository staffRepository,
                       AdminRepository adminRepository,
                       EmailVerificationTokenRepository tokenRepository,
                       NotificationService notificationService,
                       PasswordEncoder passwordEncoder,
                       CafeClockService clockService) {
        this.userAccountRepository = userAccountRepository;
        this.studentRepository = studentRepository;
        this.staffRepository = staffRepository;
        this.adminRepository = adminRepository;
        this.tokenRepository = tokenRepository;
        this.notificationService = notificationService;
        this.passwordEncoder = passwordEncoder;
        this.clockService = clockService;
    }

    @Transactional
    public String registerStudent(StudentRegisterRequest req) {
        String email = req.getEmail().trim().toLowerCase();
        String usn = req.getUsn().trim().toUpperCase();

        if (enforceCollegeEmail && !email.endsWith("@" + emailDomain.toLowerCase())) {
            throw new BusinessRuleException("Please register using your college email (@" + emailDomain + ").");
        }
        if (userAccountRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessRuleException("An account with this email already exists.");
        }
        if (studentRepository.existsByUsnIgnoreCase(usn)) {
            throw new BusinessRuleException("A student with USN " + usn + " is already registered.");
        }

        String baseUsername = email.contains("@") ? email.substring(0, email.indexOf('@')) : usn.toLowerCase();
        String username = baseUsername;
        int suffix = 1;
        while (userAccountRepository.existsByUsernameIgnoreCase(username)) {
            username = baseUsername + suffix++;
        }

        UserAccount user = userAccountRepository.save(new UserAccount(
                email,
                username,
                passwordEncoder.encode(req.getPassword()),
                req.getFullName().trim(),
                Role.STUDENT,
                false
        ));

        studentRepository.save(new Student(
                user,
                usn,
                req.getDepartment() == null ? "General" : req.getDepartment().trim(),
                req.getPhone() == null ? "" : req.getPhone().trim()
        ));

        String rawToken = UUID.randomUUID().toString().replace("-", "");
        tokenRepository.save(new EmailVerificationToken(user, rawToken, clockService.now().plusHours(24)));
        return rawToken;
    }

    @Transactional
    public UserAccount verifyEmailToken(String rawToken) {
        EmailVerificationToken token = tokenRepository.findByToken(rawToken)
                .orElseThrow(() -> new BusinessRuleException("Invalid verification token."));
        if (token.isUsed()) {
            throw new BusinessRuleException("This verification link has already been used.");
        }
        if (token.getExpiresAt().isBefore(clockService.now())) {
            throw new BusinessRuleException("This verification link has expired.");
        }
        token.setUsed(true);
        tokenRepository.save(token);

        UserAccount user = token.getUser();
        user.setEmailVerified(true);
        return userAccountRepository.save(user);
    }

    @Transactional
    public UserSummaryDto createStaffAccount(CreateStaffRequest req) {
        String email = req.getEmail().trim().toLowerCase();
        String username = req.getUsername().trim().toLowerCase();
        String empId = req.getEmployeeId().trim().toUpperCase();

        if (userAccountRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessRuleException("Email is already registered.");
        }
        if (userAccountRepository.existsByUsernameIgnoreCase(username)) {
            throw new BusinessRuleException("Username is already taken.");
        }
        if (staffRepository.existsByEmployeeIdIgnoreCase(empId)) {
            throw new BusinessRuleException("Employee ID " + empId + " already exists.");
        }

        UserAccount user = userAccountRepository.save(new UserAccount(
                email,
                username,
                passwordEncoder.encode(req.getPassword()),
                req.getFullName().trim(),
                Role.STAFF,
                true
        ));
        Staff staff = staffRepository.save(new Staff(
                user,
                empId,
                req.getDesignation().trim(),
                req.getPhone() == null ? "" : req.getPhone().trim()
        ));
        return toUserSummary(user, staff.getEmployeeId(), staff.getDesignation());
    }

    /**
     * Demo Gmail Sign-In / Sign-Up: creates or retrieves a verified STUDENT account for a @gmail.com address.
     * Refuses STAFF/ADMIN emails to prevent privilege escalation.
     */
    @Transactional
    public UserAccount findOrCreateGmailDemoStudent(String rawEmail, String rawName, String rawUsn, String rawDepartment) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new BusinessRuleException("Please enter your Gmail address.");
        }
        String email = rawEmail.trim().toLowerCase();
        if (!email.matches("^[a-z0-9._%+\\-]+@(gmail\\.com|googlemail\\.com)$")) {
            throw new BusinessRuleException("Demo Gmail sign-in requires a valid @gmail.com address.");
        }

        Optional<UserAccount> existingOpt = userAccountRepository.findByEmailIgnoreCase(email);
        if (existingOpt.isPresent()) {
            UserAccount existing = existingOpt.get();
            if (existing.getRole() != Role.STUDENT) {
                throw new BusinessRuleException("Staff and Admin accounts must sign in using their password.");
            }
            if (!existing.isEnabled()) {
                throw new BusinessRuleException("This student account has been disabled by an administrator.");
            }
            if (!existing.isEmailVerified()) {
                existing.setEmailVerified(true);
                existing = userAccountRepository.save(existing);
            }
            return existing;
        }

        String displayName = (rawName == null || rawName.isBlank())
                ? deriveNameFromEmail(email)
                : rawName.trim();

        String baseUsername = email.substring(0, email.indexOf('@')).replaceAll("[^a-z0-9._]", "");
        if (baseUsername.isBlank()) {
            baseUsername = "gmailuser";
        }
        String username = baseUsername;
        int suffix = 1;
        while (userAccountRepository.existsByUsernameIgnoreCase(username)) {
            username = baseUsername + suffix++;
        }

        String usn;
        if (rawUsn != null && !rawUsn.isBlank()) {
            usn = rawUsn.trim().toUpperCase();
            if (studentRepository.existsByUsnIgnoreCase(usn)) {
                throw new BusinessRuleException("USN " + usn + " is already registered to another account.");
            }
        } else {
            long seq = studentRepository.count() + 1;
            usn = String.format("1BG25GM%03d", seq);
            while (studentRepository.existsByUsnIgnoreCase(usn)) {
                seq++;
                usn = String.format("1BG25GM%03d", seq);
            }
        }

        String randomSecret = UUID.randomUUID().toString();
        UserAccount user = userAccountRepository.save(new UserAccount(
                email,
                username,
                passwordEncoder.encode(randomSecret),
                displayName,
                Role.STUDENT,
                true
        ));

        String dept = (rawDepartment == null || rawDepartment.isBlank()) ? "BNMIT Student (Gmail Demo)" : rawDepartment.trim();
        studentRepository.save(new Student(user, usn, dept, ""));

        notificationService.notifyUser(
                user,
                "Welcome via Gmail Demo!",
                "Hi " + displayName + ", your demo student account (" + usn + ") is verified and ready. Try pre-ordering Morning South Indian, Lunch, or Always-Available Snacks!",
                NotificationType.ORDER,
                null
        );
        return user;
    }

    private String deriveNameFromEmail(String email) {
        String local = email.substring(0, email.indexOf('@'));
        String cleaned = local.replaceAll("[._\\-]+", " ").replaceAll("\\d+", " ").trim();
        if (cleaned.isBlank()) {
            return "Gmail Student";
        }
        String[] parts = cleaned.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }

    @Transactional
    public UserSummaryDto toggleUserEnabled(Long userId, boolean enabled) {
        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (user.getRole() == Role.ADMIN && !enabled) {
            throw new BusinessRuleException("Administrator account cannot be disabled.");
        }
        user.setEnabled(enabled);
        userAccountRepository.save(user);
        return buildSummary(user);
    }

    @Transactional(readOnly = true)
    public List<UserSummaryDto> listAllUsers() {
        List<UserSummaryDto> result = new ArrayList<>();
        for (Student st : studentRepository.findAllByOrderByUserFullNameAsc()) {
            result.add(toUserSummary(st.getUser(), st.getUsn(), st.getDepartment()));
        }
        for (Staff sf : staffRepository.findAllByOrderByUserFullNameAsc()) {
            result.add(toUserSummary(sf.getUser(), sf.getEmployeeId(), sf.getDesignation()));
        }
        for (Admin ad : adminRepository.findAll()) {
            result.add(toUserSummary(ad.getUser(), ad.getAdminCode(), "Administrator"));
        }
        return result;
    }

    @Transactional
    public void updateStudentProfile(Student student, String fullName, String department, String phone) {
        UserAccount user = student.getUser();
        if (fullName != null && !fullName.isBlank()) {
            user.setFullName(fullName.trim());
            userAccountRepository.save(user);
        }
        if (department != null) {
            student.setDepartment(department.trim());
        }
        if (phone != null) {
            student.setPhone(phone.trim());
        }
        studentRepository.save(student);
    }

    private UserSummaryDto buildSummary(UserAccount u) {
        return switch (u.getRole()) {
            case STUDENT -> studentRepository.findByUserId(u.getId())
                    .map(s -> toUserSummary(u, s.getUsn(), s.getDepartment()))
                    .orElse(toUserSummary(u, "-", "Student"));
            case STAFF -> staffRepository.findByUserId(u.getId())
                    .map(s -> toUserSummary(u, s.getEmployeeId(), s.getDesignation()))
                    .orElse(toUserSummary(u, "-", "Staff"));
            case ADMIN -> adminRepository.findByUserId(u.getId())
                    .map(a -> toUserSummary(u, a.getAdminCode(), "Administrator"))
                    .orElse(toUserSummary(u, "ADMIN", "Administrator"));
        };
    }

    private UserSummaryDto toUserSummary(UserAccount u, String identifier, String detail) {
        return new UserSummaryDto(
                u.getId(),
                u.getFullName(),
                u.getEmail(),
                u.getUsername(),
                u.getRole(),
                identifier,
                detail,
                u.isEnabled(),
                u.isEmailVerified(),
                u.getCreatedAt().format(CafeClockService.DATE_TIME_FMT)
        );
    }
}
