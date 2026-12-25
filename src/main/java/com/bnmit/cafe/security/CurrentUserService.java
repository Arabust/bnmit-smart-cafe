package com.bnmit.cafe.security;

import com.bnmit.cafe.exception.ResourceNotFoundException;
import com.bnmit.cafe.exception.UnauthorizedAccessException;
import com.bnmit.cafe.model.Staff;
import com.bnmit.cafe.model.Student;
import com.bnmit.cafe.model.UserAccount;
import com.bnmit.cafe.repository.StaffRepository;
import com.bnmit.cafe.repository.StudentRepository;
import com.bnmit.cafe.repository.UserAccountRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserService {

    private final UserAccountRepository userAccountRepository;
    private final StudentRepository studentRepository;
    private final StaffRepository staffRepository;

    public CurrentUserService(UserAccountRepository userAccountRepository,
                              StudentRepository studentRepository,
                              StaffRepository staffRepository) {
        this.userAccountRepository = userAccountRepository;
        this.studentRepository = studentRepository;
        this.staffRepository = staffRepository;
    }

    public CafeUserPrincipal requirePrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof CafeUserPrincipal principal)) {
            throw new UnauthorizedAccessException("Please sign in to continue.");
        }
        return principal;
    }

    public UserAccount requireUserAccount() {
        CafeUserPrincipal principal = requirePrincipal();
        return userAccountRepository.findById(principal.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }

    public Student requireStudent() {
        CafeUserPrincipal principal = requirePrincipal();
        return studentRepository.findByUserId(principal.getUserId())
                .orElseThrow(() -> new UnauthorizedAccessException("Student profile not found for this account."));
    }

    public Staff findStaffOrNull() {
        CafeUserPrincipal principal = requirePrincipal();
        return staffRepository.findByUserId(principal.getUserId()).orElse(null);
    }
}
